# Flagpole (PHP)

Server-side PHP SDK for [Flagpole](https://useflagpole.dev) feature flags — a
cache-backed client on cURL (zero Composer dependencies), with a Laravel
integration.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo (`packages/server/php`). **Full documentation:**
<https://docs.useflagpole.dev/server/php>

> **Updates are by polling, not streaming.** PHP requests are short-lived, so the
> SDK caches the flag set (pass a PSR-16 cache — Laravel wires one automatically)
> for `cacheTtl` seconds: one request per TTL window refetches, the rest read the
> cache. Call `refresh()` to force a fetch.

## Installation

```bash
composer require flagpole/sdk
```

### Requirements

- PHP 8.2+, `ext-curl`, `ext-json`

## Quick start

```php
use Flagpole\FlagpoleClient;
use Flagpole\FlagpoleConfig;

$client = new FlagpoleClient(
    new FlagpoleConfig(
        apiKey: 'fp_live_your_api_key',
        environments: ['production'],
        fallbacks: ['new-checkout' => false],
    ),
    $psr16Cache,   // optional but recommended — without it every initialize() refetches
);

$client->initialize();

if ($client->isEnabled('new-checkout')) {
    // ...
}
```

`isEnabled()` never throws — it returns the configured fallback for anything it
can't resolve. `initialize()` / `refresh()` throw a `Flagpole\Exception\FlagpoleException`
on a failed fetch, but `isEnabled()` keeps working with fallbacks.

## Laravel

The service provider is auto-discovered. Publish the config and set your key:

```bash
php artisan vendor:publish --tag=flagpole-config
```

```dotenv
FLAGPOLE_API_KEY=fp_live_your_api_key
FLAGPOLE_ENVIRONMENTS=production
FLAGPOLE_CACHE_TTL=30
```

```php
use Flagpole\Laravel\Facades\Flagpole;
use Flagpole\FlagpoleClient;

// facade
if (Flagpole::isEnabled('new-checkout')) { /* … */ }

// injected
Route::get('/checkout', fn (FlagpoleClient $flagpole) =>
    $flagpole->isEnabled('new-checkout') ? 'new' : 'legacy');

// route middleware — 404 (or feature:beta-access,403) when off
Route::get('/beta', BetaController::class)->middleware('feature:beta-access');
```

```blade
@feature('new-checkout')
    <x-new-checkout />
@else
    <x-legacy-checkout />
@endfeature
```

It binds `FlagpoleClient` as a singleton using Laravel's cache store.

## Development

From `packages/server/php` in the monorepo:

```bash
composer install
vendor/bin/phpunit
vendor/bin/phpstan analyse
vendor/bin/php-cs-fixer fix
```

## License

MIT
