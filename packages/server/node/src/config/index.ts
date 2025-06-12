const ENVIRONMENTS = {
  development: {
    API_URL: 'http://localhost:5000',
    WS_URL: 'ws://localhost:5000',
  },
  staging: {
    API_URL: 'https://api.staging.useflagpole.dev',
    WS_URL: 'wss://api.staging.useflagpole.dev',
  },
  production: {
    API_URL: 'https://useflagpole-api.onrender.com',
    WS_URL: 'wss://useflagpole-api.onrender.com',
  },
} as const;

const getEnvironment = (): keyof typeof ENVIRONMENTS => {
  const nodeEnv = process.env.NODE_ENV as keyof typeof ENVIRONMENTS;

  if (nodeEnv && nodeEnv in ENVIRONMENTS) {
    return nodeEnv;
  }

  // Check for custom environment variables
  if (process.env.FLAGPOLE_ENV === 'production') return 'production';
  if (process.env.FLAGPOLE_ENV === 'staging') return 'staging';

  return 'development';
};

export const DEFAULT_CONFIG = {
  ...ENVIRONMENTS[getEnvironment()],
  VERSION: '0.0.1',
  SOCKET_TIMEOUT: 20000,
  RECONNECTION_ATTEMPTS: 5,
  RECONNECTION_DELAY: 1000,
  DEFAULT_CACHE_TTL: 300, // 5 minutes
  DEFAULT_REQUEST_TIMEOUT: 5000, // 5 seconds
  DEFAULT_RETRIES: 3,
} as const;
