<?php

declare(strict_types=1);

namespace Flagpole\Tests;

use Flagpole\Exception\ApiException;
use Flagpole\FeatureFlag;
use Flagpole\FlagpoleClient;
use Flagpole\FlagpoleConfig;
use Flagpole\Tests\Support\ArrayCache;
use Flagpole\Tests\Support\FakeTransport;
use PHPUnit\Framework\TestCase;

final class FlagpoleClientTest extends TestCase
{
    private const SAMPLE = <<<'JSON'
        [
          { "_id": "1", "name": "new-checkout", "isEnabled": true, "environments": [] },
          { "_id": "2", "name": "legacy-banner", "isEnabled": false, "environments": [] },
          { "_id": "3", "name": "staging-only", "isEnabled": true, "environments": ["staging"] }
        ]
        JSON;

    /**
     * @param list<string>|null $environments
     */
    private function client(
        FakeTransport $transport,
        ?array $environments = null,
        array $fallbacks = [],
    ): FlagpoleClient {
        return new FlagpoleClient(
            new FlagpoleConfig(
                apiKey: 'test-key',
                environments: $environments,
                fallbacks: $fallbacks,
                baseUrlOverride: 'https://example.test',
            ),
            null,
            $transport,
        );
    }

    public function testInitializeLoadsEnabledFlags(): void
    {
        $client = $this->client(new FakeTransport(self::SAMPLE));
        $client->initialize();

        self::assertTrue($client->isInitialized());
        self::assertTrue($client->isEnabled('new-checkout'));
        self::assertSame('1', $client->flag('new-checkout')?->id);
    }

    public function testDisabledFlagIsFalse(): void
    {
        $client = $this->client(new FakeTransport(self::SAMPLE));
        self::assertFalse($client->isEnabled('legacy-banner'));
    }

    public function testUnknownFlagUsesFallback(): void
    {
        $client = $this->client(new FakeTransport(self::SAMPLE), fallbacks: ['missing' => true]);
        self::assertTrue($client->isEnabled('missing'));
        self::assertFalse($client->isEnabled('also-missing'));
    }

    public function testEnvironmentTargeting(): void
    {
        $prod = $this->client(new FakeTransport(self::SAMPLE), environments: ['production']);
        self::assertFalse($prod->isEnabled('staging-only'));
        self::assertNull($prod->flag('staging-only'));

        $staging = $this->client(new FakeTransport(self::SAMPLE), environments: ['staging']);
        self::assertTrue($staging->isEnabled('staging-only'));
        self::assertTrue($staging->isEnabled('new-checkout'));
    }

    public function testInitializeThrowsOnApiErrorButClientStaysUsable(): void
    {
        $client = $this->client(new FakeTransport('nope', 401));

        try {
            $client->initialize();
            self::fail('expected an ApiException');
        } catch (ApiException $e) {
            self::assertSame(401, $e->statusCode);
        }

        self::assertFalse($client->isEnabled('new-checkout'));
        self::assertInstanceOf(ApiException::class, $client->lastError());
    }

    public function testRefreshPicksUpChanges(): void
    {
        $transport = new FakeTransport(self::SAMPLE);
        $client = $this->client($transport);
        self::assertTrue($client->isEnabled('new-checkout'));

        $transport->respondWith(
            200,
            '[{ "_id": "1", "name": "new-checkout", "isEnabled": false, "environments": [] }]',
        );
        $client->refresh();

        self::assertFalse($client->isEnabled('new-checkout'));
    }

    public function testSendsApiKeyHeaderAndEnvironmentsQuery(): void
    {
        $transport = new FakeTransport('[]');
        $client = $this->client($transport, environments: ['production', 'staging']);
        $client->initialize();

        self::assertSame('test-key', $transport->sentHeaders[0]['x-api-key']);
        self::assertStringStartsWith('https://example.test/api/feature-flags/sdk', $transport->requestedUrls[0]);
        self::assertStringContainsString('environments=production%2Cstaging', $transport->requestedUrls[0]);
    }

    public function testCacheServesFlagsWithoutRefetching(): void
    {
        $transport = new FakeTransport(self::SAMPLE);
        $cache = new ArrayCache();
        $config = new FlagpoleConfig(apiKey: 'k', baseUrlOverride: 'https://example.test');

        (new FlagpoleClient($config, $cache, $transport))->initialize();
        self::assertCount(1, $transport->requestedUrls);

        $second = new FlagpoleClient($config, $cache, $transport);
        $second->initialize();

        self::assertCount(1, $transport->requestedUrls, 'the second client reads the cache');
        self::assertTrue($second->isEnabled('new-checkout'));
    }

    public function testFromArrayFallsBackToPlainIdKey(): void
    {
        $flag = FeatureFlag::fromArray(['id' => 'plain', 'name' => 'x', 'isEnabled' => true]);
        self::assertSame('plain', $flag->id);
    }
}
