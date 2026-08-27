import { Platform } from "react-native";

const ENVIRONMENTS = {
  development: {
    API_URL: "http://localhost:5000",
    WS_URL: "ws://localhost:5000",
  },
  staging: {
    API_URL: "https://api.staging.useflagpole.dev",
    WS_URL: "wss://api.staging.useflagpole.dev",
  },
  production: {
    API_URL: "https://useflagpole-api.onrender.com",
    WS_URL: "wss://useflagpole-api.onrender.com",
  },
} as const;

const getEnvironment = () => {
  // In React Native, you might want to use environment variables or build configs
  // For now, defaulting to development - you can customize this based on your setup
  return __DEV__ ? "development" : "production";
};

export const DEFAULT_CONFIG = {
  ...ENVIRONMENTS[getEnvironment()],
  VERSION: "0.0.2",
  SOCKET_TIMEOUT: 20000,
  RECONNECTION_ATTEMPTS: 5,
  RECONNECTION_DELAY: 1000,
} as const;
