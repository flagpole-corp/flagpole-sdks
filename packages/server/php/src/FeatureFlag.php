<?php

declare(strict_types=1);

namespace Flagpole;

/**
 * A single feature flag as returned by the Flagpole API.
 *
 * `$createdAt` / `$updatedAt` are the raw ISO-8601 strings from the API.
 */
final class FeatureFlag
{
    /**
     * @param array<string, mixed> $conditions
     * @param list<string>         $environments
     */
    public function __construct(
        public readonly string $id,
        public readonly string $name,
        public readonly string $description,
        public readonly bool $isEnabled,
        public readonly string $project,
        public readonly string $organization,
        public readonly array $conditions,
        public readonly array $environments,
        public readonly ?string $createdAt,
        public readonly ?string $updatedAt,
    ) {
    }

    /**
     * @param array<string, mixed> $data
     */
    public static function fromArray(array $data): self
    {
        $conditions = $data['conditions'] ?? null;
        $environments = $data['environments'] ?? null;

        return new self(
            id: (string) ($data['_id'] ?? $data['id'] ?? ''),
            name: (string) ($data['name'] ?? ''),
            description: (string) ($data['description'] ?? ''),
            isEnabled: (bool) ($data['isEnabled'] ?? false),
            project: (string) ($data['project'] ?? ''),
            organization: (string) ($data['organization'] ?? ''),
            conditions: is_array($conditions) ? $conditions : [],
            environments: is_array($environments)
                ? array_values(array_map(static fn ($env): string => (string) $env, $environments))
                : [],
            createdAt: isset($data['createdAt']) ? (string) $data['createdAt'] : null,
            updatedAt: isset($data['updatedAt']) ? (string) $data['updatedAt'] : null,
        );
    }
}
