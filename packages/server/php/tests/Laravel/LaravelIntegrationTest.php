<?php

declare(strict_types=1);

namespace Flagpole\Tests\Laravel;

use Flagpole\Laravel\Facades\Flagpole;
use Flagpole\Laravel\FlagpoleServiceProvider;
use Flagpole\Tests\Support\FakeTransport;
use Flagpole\Transport\Transport;
use Illuminate\Support\Facades\Blade;
use Orchestra\Testbench\TestCase;

final class LaravelIntegrationTest extends TestCase
{
    private const FLAGS = <<<'JSON'
        [
          { "_id": "1", "name": "beta", "isEnabled": true, "environments": [] },
          { "_id": "2", "name": "off", "isEnabled": false, "environments": [] }
        ]
        JSON;

    protected function getPackageProviders($app): array
    {
        return [FlagpoleServiceProvider::class];
    }

    protected function defineEnvironment($app): void
    {
        $app['config']->set('flagpole.api_key', 'test-key');
        $app['config']->set('flagpole.cache_ttl', 0);
        $app->instance(Transport::class, new FakeTransport(self::FLAGS));
    }

    public function testFacadeReadsFlags(): void
    {
        self::assertTrue(Flagpole::isEnabled('beta'));
        self::assertFalse(Flagpole::isEnabled('off'));
        self::assertFalse(Flagpole::isEnabled('unknown'));
    }

    public function testMiddlewareGates(): void
    {
        $this->app['router']->get('/on', static fn () => 'ok')->middleware('feature:beta');
        $this->app['router']->get('/gated', static fn () => 'ok')->middleware('feature:off');

        $this->get('/on')->assertOk();
        $this->get('/gated')->assertNotFound();
    }

    public function testBladeDirective(): void
    {
        $rendered = Blade::render('@feature("beta")on@else off@endfeature @feature("off")on@else off@endfeature');

        self::assertStringContainsString('on', $rendered);
        self::assertStringContainsString('off', $rendered);
    }
}
