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
  /** Your customer/tenant identifier, matched by "Tenants" in user targeting rules. */
  tenantId?: string;
  userType?: string;
  email?: string;
  /** ISO 3166-1 alpha-2 country code. */
  country?: string;
  region?: string;
  browser?: string;
  os?: string;
  version?: string;
  mobile?: boolean;
  [key: string]: any;
}
