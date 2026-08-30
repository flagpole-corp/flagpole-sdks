<?php

declare(strict_types=1);

namespace Flagpole\Laravel;

use Flagpole\FlagpoleClient;
use Flagpole\FlagpoleConfig;
use Flagpole\FlagpoleEnvironment;
use Flagpole\Transport\Transport;
use Illuminate\Contracts\Foundation\Application;
use Illuminate\Routing\Router;
use Illuminate\Support\Facades\Blade;
use Illuminate\Support\ServiceProvider;
use Psr\SimpleCache\CacheInterface;

final class FlagpoleServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        $this->mergeConfigFrom(__DIR__ . '/../../config/flagpole.php', 'flagpole');

        $this->app->singleton(FlagpoleClient::class, static function (Application $app): FlagpoleClient {
            /** @var array<string, mixed> $c */
            $c = $app['config']->get('flagpole', []);

            /** @var list<string> $environments */
            $environments = array_values(array_map('strval', (array) ($c['environments'] ?? [])));

            /** @var array<string, bool> $fallbacks */
            $fallbacks = (array) ($c['fallbacks'] ?? []);

            $config = new FlagpoleConfig(
                apiKey: (string) ($c['api_key'] ?? ''),
                environment: FlagpoleEnvironment::tryFrom((string) ($c['environment'] ?? 'production'))
                    ?? FlagpoleEnvironment::Production,
                environments: $environments === [] ? null : $environments,
                cacheTtl: (int) ($c['cache_ttl'] ?? 30),
                requestTimeout: (int) ($c['request_timeout'] ?? 10),
                fallbacks: $fallbacks,
            );

            /** @var CacheInterface $cache */
            $cache = $app['cache.store'];

            $transport = $app->bound(Transport::class) ? $app->make(Transport::class) : null;

            return new FlagpoleClient($config, $cache, $transport);
        });

        $this->app->alias(FlagpoleClient::class, 'flagpole');
    }

    public function boot(): void
    {
        $this->publishes([
            __DIR__ . '/../../config/flagpole.php' => $this->app->configPath('flagpole.php'),
        ], 'flagpole-config');

        /** @var Router $router */
        $router = $this->app['router'];
        $router->aliasMiddleware('feature', RequireFeatureFlag::class);

        Blade::if('feature', function (string $name): bool {
            return $this->app->make(FlagpoleClient::class)->isEnabled($name);
        });
    }
}
