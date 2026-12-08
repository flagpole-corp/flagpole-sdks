export * from './lib/node.js';
export { FlagpoleClient } from './lib/FlagpoleClient';
export { evaluateConditions, fnv1a32 } from './lib/evaluate';

export * from './types';

export {
  flagpoleMiddleware,
  requireFeatureFlag,
  conditionalMiddleware,
} from './middleware';

export {
  FeatureFlag,
  FeatureFlagClass,
  FeatureFlagProperty,
  setGlobalFlagpoleClient,
} from './decorators';

export {
  withFeatureFlag,
  checkMultipleFlags,
  createFlagValidator,
  ABTest,
  FlagPoller,
  createEnvironmentAwareClient,
} from './utils';

export { MemoryCache } from './utils/cache';

export { ConsoleLogger, NoOpLogger, createLogger } from './utils/logger';

export { HttpClient } from './utils/httpClient';
