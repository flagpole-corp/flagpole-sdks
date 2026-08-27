# @flagpole/react-native

React Native SDK for [Flagpole](https://useflagpole.dev) feature flags — the same
API as `@flagpole/react` (provider, hooks, HOC) plus battery-conscious
app-state-aware WebSocket handling: the connection drops in the background and
resyncs on foreground.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/client/react-native>

## Installation

```bash
npm install @flagpole/react-native
```

Requires React >= 16.8 and React Native >= 0.60.

## Quick start

```tsx
import { FeatureFlagProvider, useFeatureFlag, useFeatureFlags } from '@flagpole/react-native';
import { View, Text, ActivityIndicator } from 'react-native';

export default function Root() {
  return (
    <FeatureFlagProvider apiKey="fp_live_your_api_key" environments={['production']}>
      <Home />
    </FeatureFlagProvider>
  );
}

function Home() {
  const showNewDesign = useFeatureFlag('new-home-design');
  const { isLoading, error } = useFeatureFlags();

  if (isLoading) return <ActivityIndicator />;
  if (error) return <Text>{error.message}</Text>;

  return <View>{showNewDesign ? <NewHome /> : <Home2 />}</View>;
}
```

The environment defaults to `development` when `__DEV__` is true, `production`
otherwise; override it with the `environments` prop.

## What's exported

`FeatureFlagProvider`, `FeatureFlagContext`, `useFeatureFlag`, `useFeatureFlags`,
`withFeatureFlag`, and the `FeatureFlag` / `Environment` / `EnvironmentConfig` /
`FeatureFlagProviderProps` / `FeatureFlagContextValue` types.

See the [docs](https://docs.useflagpole.dev/client/react-native) for the full API.

## License

ISC
