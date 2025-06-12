export const ENVIRONMENTS = ['development', 'staging', 'production'] as const;
export type Environment = (typeof ENVIRONMENTS)[number];

export interface FeatureFlag {
  _id: string;
  name: string;
  description: string;
  isEnabled: boolean;
  project: string;
  organization: string;
  conditions: Record<string, any>;
  environments: Environment[];
  createdAt: string;
  updatedAt: string;
}

export interface FeatureFlagConfig {
  apiKey: string;
  environments?: Environment[];
  cache?: {
    enabled?: boolean;
    ttl?: number; // Time to live in seconds
  };
  fallbacks?: Record<string, boolean>;
  timeout?: number; // Request timeout in milliseconds
  retries?: number;
  logger?: Logger;
}

export interface Logger {
  debug(message: string, meta?: any): void;
  info(message: string, meta?: any): void;
  warn(message: string, meta?: any): void;
  error(message: string, meta?: any): void;
}

export interface CacheEntry {
  value: FeatureFlag;
  expiresAt: number;
}

export interface EvaluationContext {
  userId?: string;
  userType?: string;
  email?: string;
  country?: string;
  browser?: string;
  os?: string;
  [key: string]: any;
}
