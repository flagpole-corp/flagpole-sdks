import { FlagpoleClient } from '../lib/FlagpoleClient';
import type { EvaluationContext } from '../types';

// Global client instance for decorators
let globalClient: FlagpoleClient | null = null;

/**
 * Set the global Flagpole client for decorators
 */
export function setGlobalFlagpoleClient(client: FlagpoleClient): void {
  globalClient = client;
}

/**
 * Method decorator that guards method execution based on feature flag
 */
export function FeatureFlag(
  flagName: string,
  options: {
    fallbackValue?: any;
    context?: EvaluationContext;
    throwOnDisabled?: boolean;
  } = {}
) {
  return function (
    target: any,
    propertyKey: string,
    descriptor: PropertyDescriptor
  ) {
    const originalMethod = descriptor.value;

    descriptor.value = async function (...args: any[]) {
      if (!globalClient) {
        throw new Error(
          'Global Flagpole client not set. Call setGlobalFlagpoleClient() first.'
        );
      }

      try {
        const isEnabled = await globalClient.isFeatureEnabled(
          flagName,
          options.context
        );

        if (isEnabled) {
          return await originalMethod.apply(this, args);
        } else {
          if (options.throwOnDisabled) {
            throw new Error(`Feature '${flagName}' is disabled`);
          }
          return options.fallbackValue;
        }
      } catch (error) {
        console.error(
          `[FeatureFlag Decorator] Error checking flag '${flagName}':`,
          error
        );

        if (options.throwOnDisabled) {
          throw error;
        }

        return options.fallbackValue;
      }
    };

    return descriptor;
  };
}

/**
 * Class decorator that conditionally enables/disables entire class based on feature flag
 */
export function FeatureFlagClass(
  flagName: string,
  options: {
    fallbackClass?: new (...args: any[]) => any;
    context?: EvaluationContext;
  } = {}
) {
  return function <T extends new (...args: any[]) => any>(constructor: T) {
    return class extends constructor {
      constructor(...args: any[]) {
        super(...args);

        // Check feature flag on instantiation
        if (globalClient) {
          globalClient
            .isFeatureEnabled(flagName, options.context)
            .then((isEnabled) => {
              if (!isEnabled && options.fallbackClass) {
                // Replace instance with fallback class
                const fallbackInstance = new options.fallbackClass(...args);
                Object.setPrototypeOf(this, fallbackInstance);
                Object.assign(this, fallbackInstance);
              }
            })
            .catch((error) => {
              console.error(
                `[FeatureFlagClass Decorator] Error checking flag '${flagName}':`,
                error
              );
            });
        }
      }
    };
  };
}

/**
 * Property decorator that conditionally sets property value based on feature flag
 */
export function FeatureFlagProperty(
  flagName: string,
  options: {
    enabledValue: any;
    disabledValue: any;
    context?: EvaluationContext;
  }
) {
  return function (target: any, propertyKey: string) {
    let value = options.disabledValue;

    // Initialize with feature flag check
    if (globalClient) {
      globalClient
        .isFeatureEnabled(flagName, options.context)
        .then((isEnabled) => {
          value = isEnabled ? options.enabledValue : options.disabledValue;
        })
        .catch((error) => {
          console.error(
            `[FeatureFlagProperty Decorator] Error checking flag '${flagName}':`,
            error
          );
          value = options.disabledValue;
        });
    }

    Object.defineProperty(target, propertyKey, {
      get() {
        return value;
      },
      set(newValue) {
        value = newValue;
      },
      enumerable: true,
      configurable: true,
    });
  };
}
