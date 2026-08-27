# @flagpole/node

Server-side Node.js SDK for [Flagpole](https://useflagpole.dev) feature flags —
flag client with an in-memory cache, real-time updates over WebSocket, Express
middleware, and method/class decorators.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/server/nodejs>

## Installation

```bash
npm install @flagpole/node
```

## Quick start

```typescript
import { FlagpoleClient } from '@flagpole/node';

const client = new FlagpoleClient({
  apiKey: 'fp_live_your_api_key',
  environments: ['production'],
  cache: { enabled: true, ttl: 300 },
  fallbacks: { 'new-feature': false },
});

await client.initialize();

const enabled = await client.isFeatureEnabled('new-feature');

// With an evaluation context
const premium = await client.isFeatureEnabled('premium-feature', {
  userId: 'user-123',
  userType: 'premium',
});
```

### Express middleware

```typescript
import express from 'express';
import { FlagpoleClient, flagpoleMiddleware, requireFeatureFlag } from '@flagpole/node';

const app = express();
const client = new FlagpoleClient({ apiKey: 'fp_live_your_api_key' });
await client.initialize();

app.use(flagpoleMiddleware(client));

app.get('/beta', requireFeatureFlag('beta-access'), (req, res) => {
  res.json({ ok: true });
});

app.get('/dashboard', async (req, res) => {
  const advanced = await req.flagpole!.isFeatureEnabled('advanced-dashboard');
  res.json({ advanced });
});
```

`express` is an optional peer dependency — install it only if you use the
middleware.

## What's exported

- `FlagpoleClient` — the flag client
- `flagpoleMiddleware`, `requireFeatureFlag`, `conditionalMiddleware` — Express
- `FeatureFlag`, `FeatureFlagClass`, `FeatureFlagProperty` — decorators
- `ABTest`, `FlagPoller`, `withFeatureFlag`, `checkMultipleFlags`,
  `createFlagValidator`, `createEnvironmentAwareClient` — helpers
- `MemoryCache`, `HttpClient`, `ConsoleLogger` / `NoOpLogger` / `createLogger`

See the [docs](https://docs.useflagpole.dev/server/nodejs) for the full API.

## License

MIT
