import { Injectable, Inject, OnDestroy } from "@angular/core";
import { BehaviorSubject, Observable } from "rxjs";
import { HttpClient, HttpHeaders } from "@angular/common/http";
import { io, Socket } from "socket.io-client";
import { FeatureFlag, Environment, ENVIRONMENTS } from "../types";
import { DEFAULT_CONFIG } from "../config/config";
import {
  FEATURE_FLAG_CONFIG,
  FeatureFlagConfig,
} from "../tokens/feature-flag.token";

@Injectable({
  providedIn: "root",
})
export class FeatureFlagService implements OnDestroy {
  private socket: Socket | null = null;
  private flagsSubject = new BehaviorSubject<Record<string, FeatureFlag>>({});
  private loadingSubject = new BehaviorSubject<boolean>(true);
  private errorSubject = new BehaviorSubject<Error | null>(null);

  public flags$: Observable<Record<string, FeatureFlag>> =
    this.flagsSubject.asObservable();
  public isLoading$: Observable<boolean> = this.loadingSubject.asObservable();
  public error$: Observable<Error | null> = this.errorSubject.asObservable();

  private activeEnvironments: Environment[];

  constructor(
    private http: HttpClient,
    @Inject(FEATURE_FLAG_CONFIG) private config: FeatureFlagConfig
  ) {
    this.activeEnvironments = this.config.environments || [...ENVIRONMENTS];
    this.initialize();
  }

  private async initialize(): Promise<void> {
    await this.fetchFlags();
    this.initializeWebSocket();
  }

  private async fetchFlags(): Promise<void> {
    try {
      const headers = new HttpHeaders({
        "x-api-key": this.config.apiKey,
      });

      const flags = await this.http
        .get<FeatureFlag[]>(`${DEFAULT_CONFIG.API_URL}/api/feature-flags/sdk`, {
          headers,
        })
        .toPromise();

      if (flags) {
        const flagsMap = flags.reduce((acc, flag) => {
          if (
            !flag.environments?.length ||
            flag.environments.some((env) =>
              this.activeEnvironments.includes(env)
            )
          ) {
            acc[flag.name] = flag;
          }
          return acc;
        }, {} as Record<string, FeatureFlag>);

        this.flagsSubject.next(flagsMap);
        this.errorSubject.next(null);
      }
    } catch (err) {
      console.error("[FlagPole SDK] Error fetching flags:", err);
      this.errorSubject.next(
        err instanceof Error ? err : new Error("Failed to fetch flags")
      );
    } finally {
      this.loadingSubject.next(false);
    }
  }

  private initializeWebSocket(): void {
    const wsUrl = DEFAULT_CONFIG.WS_URL;
    console.log("[FlagPole SDK] WS URL before initialization:", wsUrl);

    this.socket = io(wsUrl, {
      auth: { apiKey: this.config.apiKey },
      query: {
        environments: this.activeEnvironments.join(","),
      },
      forceNew: true,
      path: "/socket.io",
      transports: ["websocket", "polling"],
      autoConnect: true,
      reconnection: true,
      reconnectionAttempts: 3,
    });

    this.socket.on("connect", () => {
      console.log("[FlagPole SDK] Connected to WebSocket");
      this.errorSubject.next(null);
    });

    this.socket.on("connect_error", (err) => {
      console.error("[FlagPole SDK] Failed to connect:", err);
      this.errorSubject.next(
        err instanceof Error ? err : new Error("WebSocket connection failed")
      );
    });

    this.socket.on("featureFlagUpdate", (updatedFlag: FeatureFlag) => {
      if (
        !updatedFlag.environments?.length ||
        updatedFlag.environments.some((env) =>
          this.activeEnvironments.includes(env)
        )
      ) {
        const currentFlags = this.flagsSubject.value;
        this.flagsSubject.next({
          ...currentFlags,
          [updatedFlag.name]: updatedFlag,
        });
      }
    });

    this.socket.on("featureFlagDelete", (flagId: string) => {
      const currentFlags = this.flagsSubject.value;
      const newFlags = { ...currentFlags };
      const flagName = Object.keys(newFlags).find(
        (name) => newFlags[name]._id === flagId
      );
      if (flagName) {
        delete newFlags[flagName];
        this.flagsSubject.next(newFlags);
      }
    });
  }

  public isFeatureEnabled(flagName: string): boolean {
    const flags = this.flagsSubject.value;
    const flag = flags[flagName];

    if (!flag) {
      console.warn(`[FlagPole SDK] Flag "${flagName}" not found`);
      return false;
    }

    return (
      flag.isEnabled &&
      (!flag.environments?.length ||
        flag.environments.some((env) => this.activeEnvironments.includes(env)))
    );
  }

  public getFlag(flagName: string): FeatureFlag | null {
    const flags = this.flagsSubject.value;
    return flags[flagName] || null;
  }

  public getAllFlags(): Record<string, FeatureFlag> {
    return this.flagsSubject.value;
  }

  ngOnDestroy(): void {
    if (this.socket) {
      this.socket.disconnect();
    }
  }
}
