import React, {
  FC,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { io, Socket } from "socket.io-client";
import { AppState, AppStateStatus } from "react-native";
import { FeatureFlagContext } from "./Context";
import { FeatureFlag, FeatureFlagProviderProps } from "./types";
import { DEFAULT_CONFIG } from "./config";
import { ENVIRONMENTS } from "./types/environment.type";
import { ApiClient } from "./utils/networkUtils";

/** Response header naming the API key's environment (flagpole-sdks spec/evaluation.md). */
const ENVIRONMENT_HEADER = "x-flagpole-environment";

/** An environment key, or null for "*", blank or a missing header. */
export const scopedEnvironment = (header: string | null | undefined): string | null => {
  const value = header?.trim() ?? "";
  return value && value !== "*" ? value : null;
};

const matches = (flag: FeatureFlag, environments: string[]): boolean =>
  !flag.environments?.length ||
  flag.environments.some((env) => environments.includes(env));

export const FeatureFlagProvider: FC<FeatureFlagProviderProps> = ({
  apiKey,
  environments,
  children,
}): JSX.Element => {
  const [socket, setSocket] = useState<Socket | null>(null);
  const [flags, setFlags] = useState<Record<string, FeatureFlag>>({});
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);
  const [appState, setAppState] = useState<AppStateStatus>(
    AppState.currentState
  );

  const configuredEnvironments = useMemo(
    () => environments || [...ENVIRONMENTS],
    [environments]
  );
  // An environment-scoped API key decides the environment; it replaces the
  // configured list once the server reports it.
  const [serverEnvironment, setServerEnvironment] = useState<string | null>(
    null
  );
  const activeEnvironments = useMemo(
    () => (serverEnvironment ? [serverEnvironment] : configuredEnvironments),
    [serverEnvironment, configuredEnvironments]
  );
  const activeEnvironmentsRef = useRef<string[]>(activeEnvironments);
  activeEnvironmentsRef.current = activeEnvironments;

  const apiClient = useMemo(
    () => new ApiClient(DEFAULT_CONFIG.API_URL, apiKey),
    [apiKey]
  );

  // Handle app state changes
  useEffect(() => {
    const handleAppStateChange = (nextAppState: AppStateStatus) => {
      if (appState.match(/inactive|background/) && nextAppState === "active") {
        // App has come to the foreground - reconnect socket if needed
        if (socket && !socket.connected) {
          socket.connect();
        }
      } else if (nextAppState.match(/inactive|background/)) {
        // App is going to background - optionally disconnect socket to save battery
        if (socket && socket.connected) {
          socket.disconnect();
        }
      }
      setAppState(nextAppState);
    };

    const subscription = AppState.addEventListener(
      "change",
      handleAppStateChange
    );
    return () => subscription?.remove();
  }, [appState, socket]);

  // Fetch initial flags
  useEffect(() => {
    const fetchFlags = async () => {
      try {
        const { data, headers } = await apiClient.getWithHeaders<
          FeatureFlag[]
        >("/api/feature-flags/sdk");
        const scoped = scopedEnvironment(headers.get(ENVIRONMENT_HEADER));
        setServerEnvironment(scoped);
        const filter = scoped ? [scoped] : configuredEnvironments;

        setFlags(
          data.reduce((acc, flag) => {
            if (matches(flag, filter)) {
              acc[flag.name] = flag;
            }
            return acc;
          }, {} as Record<string, FeatureFlag>)
        );
        setError(null);
      } catch (err) {
        console.error("[FlagPole SDK] Error fetching flags:", err);
        setError(
          err instanceof Error ? err : new Error("Failed to fetch flags")
        );
      } finally {
        setIsLoading(false);
      }
    };

    fetchFlags();
  }, [configuredEnvironments.join(","), apiClient]);

  // WebSocket connection
  useEffect(() => {
    const wsUrl = DEFAULT_CONFIG.WS_URL;
    console.log("[FlagPole SDK] WS URL before initialization:", wsUrl);

    const socketInstance = io(wsUrl, {
      auth: { apiKey },
      query: {
        environments: configuredEnvironments.join(","),
      },
      forceNew: true,
      path: "/socket.io",
      transports: ["websocket", "polling"],
      autoConnect: appState === "active",
      reconnection: true,
      reconnectionAttempts: 3,
      timeout: 20000,
    });

    socketInstance.on("connect", () => {
      console.log("[FlagPole SDK] Connected to WebSocket");
      setError(null);
    });

    socketInstance.on("connect_error", (err) => {
      console.error("[FlagPole SDK] Failed to connect:", err);
      setError(
        err instanceof Error ? err : new Error("WebSocket connection failed")
      );
    });

    socketInstance.on("disconnect", (reason) => {
      console.log("[FlagPole SDK] Disconnected:", reason);
    });

    socketInstance.on("featureFlagUpdate", (updatedFlag: FeatureFlag) => {
      if (matches(updatedFlag, activeEnvironmentsRef.current)) {
        setFlags((prevFlags) => ({
          ...prevFlags,
          [updatedFlag.name]: updatedFlag,
        }));
      }
    });

    socketInstance.on("featureFlagDelete", (flagId: string) => {
      setFlags((prevFlags) => {
        const newFlags = { ...prevFlags };
        const flagName = Object.keys(newFlags).find(
          (name) => newFlags[name]._id === flagId
        );
        if (flagName) {
          delete newFlags[flagName];
        }
        return newFlags;
      });
    });

    setSocket(socketInstance);

    return () => {
      socketInstance.disconnect();
    };
  }, [configuredEnvironments.join(","), apiKey, appState]);

  const isFeatureEnabled = useCallback(
    (flagName: string): boolean => {
      const flag = flags[flagName];
      if (!flag) {
        console.warn(`[FlagPole SDK] Flag "${flagName}" not found`);
        return false;
      }

      return flag.isEnabled && matches(flag, activeEnvironments);
    },
    [flags, activeEnvironments]
  );

  return (
    <FeatureFlagContext.Provider
      value={{ flags, isLoading, error, isFeatureEnabled }}
    >
      {children}
    </FeatureFlagContext.Provider>
  );
};
