import { FlagpoleClient } from '../lib/FlagpoleClient';
import type { EvaluationContext } from '../types';

/**
 * Higher-order function that wraps a function with feature flag checking
 */
export function withFeatureFlag<T extends (...args: any[]) => any>(
  client: FlagpoleClient,
  flagName: string,
  fn: T,
  options: {
    fallbackFn?: T;
    context?: EvaluationContext;
  } = {}
): T {
  return (async (...args: Parameters<T>) => {
    try {
      const isEnabled = await client.isFeatureEnabled(
        flagName,
        options.context
      );

      if (isEnabled) {
        return await fn(...args);
      } else if (options.fallbackFn) {
        return await options.fallbackFn(...args);
      } else {
        throw new Error(`Feature '${flagName}' is disabled`);
      }
    } catch (error) {
      if (options.fallbackFn) {
        return await options.fallbackFn(...args);
      }
      throw error;
    }
  }) as T;
}

/**
 * Batch check multiple feature flags
 */
export async function checkMultipleFlags(
  client: FlagpoleClient,
  flagNames: string[],
  context?: EvaluationContext
): Promise<Record<string, boolean>> {
  const results: Record<string, boolean> = {};

  const promises = flagNames.map(async (flagName) => {
    try {
      const isEnabled = await client.isFeatureEnabled(flagName, context);
      results[flagName] = isEnabled;
    } catch (error) {
      console.error(`Error checking flag '${flagName}':`, error);
      results[flagName] = false;
    }
  });

  await Promise.all(promises);
  return results;
}

/**
 * Create a feature flag validator function
 */
export function createFlagValidator(
  client: FlagpoleClient,
  context?: EvaluationContext
) {
  return async (flagName: string): Promise<boolean> => {
    return client.isFeatureEnabled(flagName, context);
  };
}

/**
 * Utility for A/B testing
 */
export class ABTest {
  private client: FlagpoleClient;
  private testName: string;
  private variants: string[];

  constructor(
    client: FlagpoleClient,
    testName: string,
    variants: string[],
    // eslint-disable-next-line @typescript-eslint/no-unused-vars -- TODO: context is accepted but not yet forwarded to flag evaluation
    context?: EvaluationContext
  ) {
    this.client = client;
    this.testName = testName;
    this.variants = variants;
  }

  async getVariant(): Promise<string> {
    try {
      const flag = await this.client.getFlag(this.testName);

      if (!flag || !flag.isEnabled) {
        return this.variants[0]; // Return control variant
      }

      const variant = flag.conditions?.variant;

      if (variant && this.variants.includes(variant)) {
        return variant;
      }

      return this.variants[0]; // Fallback to control
    } catch (error) {
      console.error(
        `Error getting A/B test variant for '${this.testName}':`,
        error
      );
      return this.variants[0];
    }
  }

  async isVariant(variant: string): Promise<boolean> {
    const currentVariant = await this.getVariant();
    return currentVariant === variant;
  }
}

/**
 * Feature flag polling utility for long-running processes
 */
export class FlagPoller {
  private client: FlagpoleClient;
  private interval: number;
  private callbacks: Map<string, ((isEnabled: boolean) => void)[]> = new Map();
  private timers: Map<string, NodeJS.Timeout> = new Map();

  constructor(client: FlagpoleClient, interval: number = 60000) {
    this.client = client;
    this.interval = interval;
  }

  /**
   * Watch a feature flag for changes
   */
  watch(
    flagName: string,
    callback: (isEnabled: boolean) => void,
    context?: EvaluationContext
  ): () => void {
    const callbacks = this.callbacks.get(flagName) || [];
    callbacks.push(callback);
    this.callbacks.set(flagName, callbacks);

    // Start polling if this is the first callback for this flag
    if (callbacks.length === 1) {
      this.startPolling(flagName, context);
    }

    // Return unwatch function
    return () => {
      const currentCallbacks = this.callbacks.get(flagName) || [];
      const index = currentCallbacks.indexOf(callback);
      if (index > -1) {
        currentCallbacks.splice(index, 1);

        if (currentCallbacks.length === 0) {
          this.stopPolling(flagName);
          this.callbacks.delete(flagName);
        }
      }
    };
  }

  private startPolling(flagName: string, context?: EvaluationContext): void {
    let lastValue: boolean | null = null;

    const poll = async () => {
      try {
        const isEnabled = await this.client.isFeatureEnabled(flagName, context);

        if (lastValue !== isEnabled) {
          lastValue = isEnabled;
          const callbacks = this.callbacks.get(flagName) || [];
          callbacks.forEach((callback) => {
            try {
              callback(isEnabled);
            } catch (error) {
              console.error(`Error in flag callback for '${flagName}':`, error);
            }
          });
        }
      } catch (error) {
        console.error(`Error polling flag '${flagName}':`, error);
      }
    };

    // Initial check
    poll();

    // Set up interval
    const timer = setInterval(poll, this.interval);
    this.timers.set(flagName, timer);
  }

  private stopPolling(flagName: string): void {
    const timer = this.timers.get(flagName);
    if (timer) {
      clearInterval(timer);
      this.timers.delete(flagName);
    }
  }

  /**
   * Stop watching all flags and clean up
   */
  destroy(): void {
    for (const timer of this.timers.values()) {
      clearInterval(timer);
    }
    this.timers.clear();
    this.callbacks.clear();
  }
}

/**
 * Environment-based feature flag utility
 */
export function createEnvironmentAwareClient(
  baseConfig: any,
  environmentOverrides: Record<string, Partial<any>> = {}
): FlagpoleClient {
  const env = process.env.NODE_ENV || 'development';
  const config = {
    ...baseConfig,
    ...environmentOverrides[env],
  };

  return new FlagpoleClient(config);
}
