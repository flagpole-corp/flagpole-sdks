<?php

declare(strict_types=1);

namespace Flagpole\Tests;

use Flagpole\FeatureFlag;
use PHPUnit\Framework\TestCase;

final class FeatureFlagTest extends TestCase
{
    public function testDecodesAFullPayload(): void
    {
        /** @var array<string, mixed> $data */
        $data = json_decode(<<<'JSON'
            {
              "_id": "abc123",
              "name": "promo-2026",
              "description": "spring promo",
              "isEnabled": true,
              "project": "web",
              "organization": "acme",
              "environments": ["production", "staging"],
              "conditions": { "rollout": { "percentage": 25 } },
              "createdAt": "2026-03-01T12:00:00Z",
              "__v": 3
            }
            JSON, true, 512, JSON_THROW_ON_ERROR);

        $flag = FeatureFlag::fromArray($data);

        self::assertSame('abc123', $flag->id);
        self::assertSame('promo-2026', $flag->name);
        self::assertTrue($flag->isEnabled);
        self::assertSame(['production', 'staging'], $flag->environments);
        self::assertSame('2026-03-01T12:00:00Z', $flag->createdAt);
        self::assertSame(25, $flag->conditions['rollout']['percentage']);
    }

    public function testToleratesMissingFields(): void
    {
        $flag = FeatureFlag::fromArray(['name' => 'minimal']);

        self::assertSame('minimal', $flag->name);
        self::assertSame('', $flag->id);
        self::assertFalse($flag->isEnabled);
        self::assertSame([], $flag->environments);
        self::assertSame([], $flag->conditions);
        self::assertNull($flag->createdAt);
    }
}
