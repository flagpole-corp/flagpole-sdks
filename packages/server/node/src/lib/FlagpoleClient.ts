import { io, Socket } from 'socket.io-client';
import type {
  FeatureFlag,
  FeatureFlagConfig,
  Environment,
  EvaluationContext,
  Logger,
} from '../types';
import { ENVIRONMENTS } from '../types';
import { DEFAULT_CONFIG } from '../config';
import { MemoryCache } from '../utils/cache';
import { HttpClient } from '../utils/httpClient';
import { createLogger } from '../utils/logger';
import { evaluateConditions } from './evaluate';

/** Response header naming the API key's environment (spec/evaluation.md). */
const ENVIRONMENT_HEADER = 'x-flagpole-environment';

export class FlagpoleClient {
  private config: Required<FeatureFlagConfig>;
  private cache?: MemoryCache;
  private httpClient: HttpClient;
  private socket?: Socket;
  private flags: Map<string, FeatureFlag> = new Map();
  private logger: Logger;
  private activeEnvironments: Environment[];
  /** Set from X-Flagpole-Environment when the API key is scoped to one environment. */
  private serverEnvironment: string | null = null;
  private isInitialized = false;
  private initializationPromise?: Promise<void>;

  constructor(config: FeatureFlagConfig) {
    // Set defaults
    this.config = {
      apiKey: config.apiKey,
      environments: config.environments || [...ENVIRONMENTS],
      cache: {
        enabled: config.cache?.enabled ?? true,
        ttl: config.cache?.ttl ?? DEFAULT_CONFIG.DEFAULT_CACHE_TTL,
      },
      fallbacks: config.fallbacks || {},
      timeout: config.timeout || DEFAULT_CONFIG.DEFAULT_REQUEST_TIMEOUT,
      retries: config.retries || DEFAULT_CONFIG.DEFAULT_RETRIES,
      logger: config.logger || createLogger(),
    };

    this.logger = this.config.logger;
    this.activeEnvironments = this.config.environments;

    // Initialize cache if enabled
    if (this.config.cache.enabled) {
      this.cache = new MemoryCache(this.config.cache.ttl, this.logger);
    }

    // Initialize HTTP client
    this.httpClient = new HttpClient({
      timeout: this.config.timeout,
      retries: this.config.retries,
      logger: this.logger,
    });

    this.logger.info('FlagpoleClient initialized');
  }

  /**
   * Initialize the client by fetching flags and setting up WebSocket connection
   */
  async initialize(): Promise<void> {
    if (this.isInitialized) {
      return;
    }

    if (this.initializationPromise) {
      return this.initializationPromise;
    }

    this.initializationPromise = this.performInitialization();
    return this.initializationPromise;
  }

  private async performInitialization(): Promise<void> {
    try {
      this.logger.info('Initializing FlagpoleClient...');

      await this.fetchFlags();
      this.setupWebSocketConnection();

      this.isInitialized = true;
      this.logger.info('FlagpoleClient initialization complete');
    } catch (error) {
      this.logger.error('Failed to initialize FlagpoleClient', error);
      throw error;
    }
  }

  /**
   * Fetch all feature flags from the API
   */
  private async fetchFlags(): Promise<void> {
    try {
      const url = `${DEFAULT_CONFIG.API_URL}/api/feature-flags/sdk`;
      const headers = {
        'x-api-key': this.config.apiKey,
      };

      this.logger.debug('Fetching flags from API');
      const response = await this.httpClient.getWithHeaders<FeatureFlag[]>(
        url,
        headers
      );
      this.applyServerEnvironment(response.headers[ENVIRONMENT_HEADER]);
      const flagsArray = response.data;

      // Filter flags by environment and store in memory
      const filteredFlags = flagsArray.filter((flag) =>
        this.matchesEnvironment(flag)
      );

      this.flags.clear();
      for (const flag of filteredFlags) {
        this.flags.set(flag.name, flag);

        // Cache the flag if caching is enabled
        if (this.cache) {
          this.cache.set(flag.name, flag);
        }
      }

      this.logger.info(`Loaded ${filteredFlags.length} feature flags`);
    } catch (error) {
      this.logger.error('Failed to fetch flags', error);
      throw error;
    }
  }

  /**
   * Set up WebSocket connection for real-time updates
   */
  private setupWebSocketConnection(): void {
    try {
      const wsUrl = DEFAULT_CONFIG.WS_URL;
      this.logger.debug(`Connecting to WebSocket: ${wsUrl}`);

      this.socket = io(wsUrl, {
        auth: { apiKey: this.config.apiKey },
        query: {
          environments: this.activeEnvironments.join(','),
        },
        forceNew: true,
        path: '/socket.io',
        transports: ['websocket', 'polling'],
        autoConnect: true,
        reconnection: true,
        reconnectionAttempts: DEFAULT_CONFIG.RECONNECTION_ATTEMPTS,
        reconnectionDelay: DEFAULT_CONFIG.RECONNECTION_DELAY,
      });

      this.socket.on('connect', () => {
        this.logger.info('WebSocket connected');
      });

      this.socket.on('connect_error', (error) => {
        this.logger.error('WebSocket connection error', error);
      });

      this.socket.on('disconnect', (reason) => {
        this.logger.warn(`WebSocket disconnected: ${reason}`);
      });

      this.socket.on('featureFlagUpdate', (updatedFlag: FeatureFlag) => {
        this.handleFlagUpdate(updatedFlag);
      });

      this.socket.on('featureFlagDelete', (flagId: string) => {
        this.handleFlagDelete(flagId);
      });
    } catch (error) {
      this.logger.error('Failed to setup WebSocket connection', error);
    }
  }

  /**
   * Handle real-time flag updates
   */
  private handleFlagUpdate(updatedFlag: FeatureFlag): void {
    if (this.matchesEnvironment(updatedFlag)) {
      this.flags.set(updatedFlag.name, updatedFlag);

      if (this.cache) {
        this.cache.set(updatedFlag.name, updatedFlag);
      }

      this.logger.debug(`Flag updated: ${updatedFlag.name}`);
    }
  }

  /**
   * Handle real-time flag deletions
   */
  private handleFlagDelete(flagId: string): void {
    for (const [name, flag] of this.flags.entries()) {
      if (flag._id === flagId) {
        this.flags.delete(name);

        if (this.cache) {
          this.cache.delete(name);
        }

        this.logger.debug(`Flag deleted: ${name}`);
        break;
      }
    }
  }

  /**
   * Check if a feature flag is enabled
   */
  async isFeatureEnabled(
    flagName: string,
    context?: EvaluationContext
  ): Promise<boolean> {
    await this.initialize();

    try {
      const flag = await this.getFlag(flagName);

      if (!flag) {
        const fallback = this.config.fallbacks[flagName] ?? false;
        this.logger.warn(
          `Flag not found: ${flagName}, using fallback: ${fallback}`
        );
        return fallback;
      }

      const isEnabled = this.evaluateFlag(flag, context);
      this.logger.debug(`Flag evaluation: ${flagName} = ${isEnabled}`);

      return isEnabled;
    } catch (error) {
      const fallback = this.config.fallbacks[flagName] ?? false;
      this.logger.error(
        `Error evaluating flag: ${flagName}, using fallback: ${fallback}`,
        error
      );
      return fallback;
    }
  }

  /**
   * Get a specific feature flag
   */
  async getFlag(flagName: string): Promise<FeatureFlag | null> {
    await this.initialize();

    // Try cache first
    if (this.cache) {
      const cached = this.cache.get(flagName);
      if (cached) {
        return cached;
      }
    }

    // Try memory
    const flag = this.flags.get(flagName);
    if (flag) {
      // Update cache
      if (this.cache) {
        this.cache.set(flagName, flag);
      }
      return flag;
    }

    return null;
  }

  /**
   * Get all feature flags
   */
  async getAllFlags(): Promise<Record<string, FeatureFlag>> {
    await this.initialize();

    const result: Record<string, FeatureFlag> = {};
    for (const [name, flag] of this.flags.entries()) {
      result[name] = flag;
    }
    return result;
  }

  /**
   * Evaluate a flag based on context and conditions
   */
  private evaluateFlag(
    flag: FeatureFlag,
    context?: EvaluationContext
  ): boolean {
    if (!flag.isEnabled) {
      return false;
    }

    if (!this.matchesEnvironment(flag)) {
      return false;
    }

    // Targeting rules (spec/evaluation.md)
    return evaluateConditions(flag, context ?? {});
  }

  /**
   * The environments this client evaluates for: the API key's environment
   * when the server reports one, otherwise the configured list.
   */
  get environments(): string[] {
    return this.serverEnvironment
      ? [this.serverEnvironment]
      : [...this.activeEnvironments];
  }

  private matchesEnvironment(flag: FeatureFlag): boolean {
    if (!flag.environments?.length) return true;
    const environments = this.environments;
    return flag.environments.some((env) => environments.includes(env));
  }

  /** spec/evaluation.md "The client's environment". */
  private applyServerEnvironment(header: string | string[] | undefined): void {
    const value = (Array.isArray(header) ? header[0] : header)?.trim();
    const next = value && value !== '*' ? value : null;
    if (next && next !== this.serverEnvironment) {
      this.logger.debug(
        `API key is scoped to environment "${next}"; it replaces the configured environments`
      );
    }
    this.serverEnvironment = next;
  }

  /**
   * Refresh flags from the API
   */
  async refreshFlags(): Promise<void> {
    this.logger.info('Refreshing flags from API');
    await this.fetchFlags();
  }

  /**
   * Close connections and cleanup
   */
  destroy(): void {
    if (this.socket) {
      this.socket.disconnect();
    }

    if (this.cache) {
      this.cache.clear();
    }

    this.flags.clear();
    this.isInitialized = false;
    this.initializationPromise = undefined;

    this.logger.info('FlagpoleClient destroyed');
  }

  /**
   * Get client status information
   */
  getStatus(): {
    isInitialized: boolean;
    flagCount: number;
    cacheSize: number;
    isConnected: boolean;
  } {
    return {
      isInitialized: this.isInitialized,
      flagCount: this.flags.size,
      cacheSize: this.cache?.size() || 0,
      isConnected: this.socket?.connected || false,
    };
  }
}
