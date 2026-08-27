// Main exports
export { FeatureFlagService } from "./services/FeatureFlagService";
export { useFeatureFlag } from "./composables/useFeatureFlag";
export { useFeatureFlags } from "./composables/useFeatureFlags";
export { createFlagpole } from "./plugins/flagpole";
export {
  featureFlagDirective,
  createFeatureFlagDirective,
} from "./directives/featureFlag";

// Component exports
export { default as FeatureFlagProvider } from "./components/FeatureFlagProvider.vue";

// Type exports
export * from "./types";

// Symbol exports
export { FEATURE_FLAG_SERVICE_KEY } from "./utils/symbols";
