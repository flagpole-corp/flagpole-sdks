# @flagpole/react

React SDK for [Flagpole](https://useflagpole.dev) feature flags — a provider,
`useFeatureFlag` / `useFeatureFlags` hooks, and a `withFeatureFlag` HOC, with
real-time updates over WebSocket.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/client/react>

## Installation

```bash
npm install @flagpole/react
```

Requires React >= 18.

## Quick start

```tsx
import { FeatureFlagProvider, useFeatureFlag, useFeatureFlags } from '@flagpole/react';

function App() {
  return (
    <FeatureFlagProvider apiKey="fp_live_your_api_key" environments={['production']}>
      <Dashboard />
    </FeatureFlagProvider>
  );
}

function Dashboard() {
  const showNewUI = useFeatureFlag('new-dashboard');
  const { isLoading, error } = useFeatureFlags();

  if (isLoading) return <Spinner />;
  if (error) return <p>{error.message}</p>;

  return showNewUI ? <NewDashboard /> : <LegacyDashboard />;
}
```

### HOC

```tsx
import { withFeatureFlag } from '@flagpole/react';

const Gated = withFeatureFlag(PremiumPanel, 'premium-ui', StandardPanel);
```

## What's exported

`FeatureFlagProvider`, `FeatureFlagContext`, `useFeatureFlag`, `useFeatureFlags`,
`withFeatureFlag`, and the `FeatureFlag` / `FeatureFlagProviderProps` /
`FeatureFlagContextValue` types.

See the [docs](https://docs.useflagpole.dev/client/react) for the full API,
advanced patterns, and testing.

## License

ISC
