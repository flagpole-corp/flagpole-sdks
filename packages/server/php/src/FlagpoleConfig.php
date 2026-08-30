<?php

declare(strict_types=1);

namespace Flagpole;

/** Options for a {@see FlagpoleClient}. */
final class FlagpoleConfig
{
    /**
     * @param list<string>|null    $environments Flag environments to load and evaluate against; null means "all".
     * @param int                  $cacheTtl     Seconds a cached flag set is considered fresh (see {@see FlagpoleClient}).
     * @param array<string, bool>  $fallbacks    Value returned for a flag that isn't loaded.
     */
    public function __construct(
        public readonly string $apiKey,
        public readonly FlagpoleEnvironment $environment = FlagpoleEnvironment::Production,
        public readonly ?array $environments = null,
        public readonly int $cacheTtl = 30,
        public readonly int $requestTimeout = 10,
        public readonly array $fallbacks = [],
        public readonly ?string $baseUrlOverride = null,
    ) {
    }

    public function resolvedBaseUrl(): string
    {
        return $this->baseUrlOverride ?? $this->environment->apiBaseUrl();
    }
}
