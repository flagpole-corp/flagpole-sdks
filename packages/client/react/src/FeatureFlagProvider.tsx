import React, { FC, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { io, Socket } from "socket.io-client";
import axios from "axios";
import { FeatureFlagContext } from "./Context";
import { FeatureFlag, FeatureFlagProviderProps } from "./types";
import { DEFAULT_CONFIG } from "./config";
import { ENVIRONMENTS } from "./types/environment.type";

/** Response header naming the API key's environment (flagpole-sdks spec/evaluation.md). */
const ENVIRONMENT_HEADER = "x-flagpole-environment";

/** An environment key, or null for "*", blank or a missing header. */
export const scopedEnvironment = (header: unknown): string | null => {
  const value = typeof header === "string" ? header.trim() : "";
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
  const [, setSocket] = useState<Socket | null>(null);
  const [flags, setFlags] = useState<Record<string, FeatureFlag>>({});
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);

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

  const api = axios.create({
    baseURL: `${DEFAULT_CONFIG.API_URL}/api`,
    headers: {
      "x-api-key": apiKey,
    },
    withCredentials: false,
  });

  api.interceptors.request.use((config) => {
    config.headers["Access-Control-Allow-Origin"] = "*";
    config.headers["Access-Control-Allow-Methods"] = "GET, OPTIONS";
    config.headers["Access-Control-Allow-Headers"] = "Content-Type, x-api-key";
    return config;
  });

  useEffect(() => {
    const fetchFlags = async () => {
      try {
        const { data, headers } = await api.get<FeatureFlag[]>(
          "/feature-flags/sdk"
        );
        const scoped = scopedEnvironment(headers?.[ENVIRONMENT_HEADER]);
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
  }, [configuredEnvironments.join(","), apiKey]);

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
      autoConnect: true,
      reconnection: true,
      reconnectionAttempts: 3,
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
  }, [configuredEnvironments.join(","), apiKey]);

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
