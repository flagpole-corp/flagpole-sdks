# @flagpole/vue

Vue 3 SDK for [Flagpole](https://useflagpole.dev) feature flags — composables, a
`v-feature-flag` directive, and a plugin for global access, with real-time
updates over WebSocket.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/client/vue>

## Installation

```bash
npm install @flagpole/vue
```

Requires Vue >= 3.3.

## Quick start

Register the plugin:

```typescript
// main.ts
import { createApp } from 'vue';
import { createFlagpole } from '@flagpole/vue';
import App from './App.vue';

createApp(App)
  .use(createFlagpole({ apiKey: 'fp_live_your_api_key', environments: ['production'] }))
  .mount('#app');
```

Use it in a component:

```vue
<script setup lang="ts">
import { useFeatureFlag, useFeatureFlags } from '@flagpole/vue';

const showNewUI = useFeatureFlag('new-dashboard');
const { isLoading, error } = useFeatureFlags();
</script>

<template>
  <div v-if="isLoading">Loading…</div>
  <div v-else-if="error">{{ error.message }}</div>
  <NewDashboard v-else-if="showNewUI" />
  <LegacyDashboard v-else />

  <!-- or the directive -->
  <PremiumBanner v-feature-flag="'premium-ui'" />
</template>
```

## What's exported

`createFlagpole` (plugin), `FeatureFlagProvider` (component), `useFeatureFlag`,
`useFeatureFlags`, `featureFlagDirective` / `createFeatureFlagDirective`,
`FeatureFlagService`, `FEATURE_FLAG_SERVICE_KEY`.

See the [docs](https://docs.useflagpole.dev/client/vue) for the full API, router
guards, and SSR notes.

## License

MIT
