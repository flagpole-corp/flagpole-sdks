# @flagpole/angular

Angular SDK for [Flagpole](https://useflagpole.dev) feature flags — a service,
the `*flagpoleFeature` structural directive, a `featureFlag` pipe, and a route
guard, with real-time updates over WebSocket.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/client/angular>

## Installation

```bash
npm install @flagpole/angular
```

Requires Angular >= 15.

## Quick start

Register the module:

```typescript
// app.module.ts
import { NgModule } from '@angular/core';
import { FeatureFlagModule } from '@flagpole/angular';

@NgModule({
  imports: [
    FeatureFlagModule.forRoot({
      apiKey: 'fp_live_your_api_key',
      environments: ['production'],
    }),
  ],
})
export class AppModule {}
```

Use it:

```html
<!-- directive, with a fallback -->
<app-new-dashboard *flagpoleFeature="'new-dashboard'"></app-new-dashboard>
<div *flagpoleFeature="'beta'; else stable"> … </div>
<ng-template #stable> … </ng-template>

<!-- pipe -->
<button *ngIf="'premium-ui' | featureFlag">Upgrade</button>
```

```typescript
constructor(private flags: FeatureFlagService) {}

ngOnInit() {
  if (this.flags.isFeatureEnabled('new-dashboard')) { /* … */ }
  this.flags.flags$.subscribe(all => { /* … */ });
}
```

## What's exported

`FeatureFlagModule`, `FeatureFlagService` (`flags$`, `isLoading$`, `error$`,
`isFeatureEnabled`, `getFlag`, `getAllFlags`), `FeatureFlagDirective`
(`*flagpoleFeature`), `FeatureFlagPipe` (`featureFlag`), `FeatureFlagGuard`.

See the [docs](https://docs.useflagpole.dev/client/angular) for the full API,
route guards, and reactive patterns.

## License

MIT
