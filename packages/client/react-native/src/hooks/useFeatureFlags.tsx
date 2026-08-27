import { useContext } from "react";
import { FeatureFlagContext } from "../Context";

/**
 * Hook to access all feature flags and related data from the FeatureFlagContext.
 *
 * @returns {object} An object containing:
 *   - flags: Record<string, FeatureFlag> - Object mapping flag names to their full flag data
 *   - isLoading: boolean - Loading state of the feature flags
 *   - error: Error | null - Any error that occurred while fetching flags
 *   - isFeatureEnabled: (flagName: string) => boolean - Function to check if a specific flag is enabled
 *
 * @throws {Error} If used outside of FeatureFlagProvider
 *
 * @example
 * // Basic usage
 * function MyComponent() {
 *   const { flags, isLoading, error } = useFeatureFlags();
 *
 *   if (isLoading) return <ActivityIndicator />;
 *   if (error) return <Text>Error: {error.message}</Text>;
 *
 *   return (
 *     <View>
 *       {Object.entries(flags).map(([name, flag]) => (
 *         <Text key={name}>{name}: {flag.isEnabled ? 'On' : 'Off'}</Text>
 *       ))}
 *     </View>
 *   );
 * }
 */
export function useFeatureFlags() {
  const context = useContext(FeatureFlagContext);
  if (!context) {
    throw new Error(
      "useFeatureFlags must be used within a FeatureFlagProvider"
    );
  }
  return context;
}
