<?php

declare(strict_types=1);

namespace Flagpole\Internal;

use Flagpole\Exception\ApiException;
use Flagpole\Exception\InvalidResponseException;
use Flagpole\Transport\Transport;

/**
 * Minimal REST client for the Flagpole SDK endpoint.
 *
 * @internal
 */
final class ApiClient
{
    /** Response header naming the API key's environment (spec/evaluation.md). */
    public const ENVIRONMENT_HEADER = 'X-Flagpole-Environment';

    private readonly string $endpoint;

    public function __construct(
        private readonly string $apiKey,
        string $baseUrl,
        private readonly Transport $transport,
    ) {
        $this->endpoint = rtrim($baseUrl, '/') . '/api/feature-flags/sdk';
    }

    /**
     * `GET /api/feature-flags/sdk`, optionally filtered server-side by environments.
     *
     * @param list<string>|null $environments
     *
     * @return array{flags: list<array<string, mixed>>, environment: string|null} the raw flag
     *     objects, and the API key's environment when the key is scoped to one
     */
    public function fetchFlags(?array $environments): array
    {
        $url = $this->endpoint;
        if ($environments !== null && $environments !== []) {
            $url .= '?environments=' . rawurlencode(implode(',', $environments));
        }

        $response = $this->transport->get($url, [
            'x-api-key' => $this->apiKey,
            'Accept' => 'application/json',
        ]);

        if ($response->statusCode < 200 || $response->statusCode >= 300) {
            throw new ApiException($response->statusCode, $response->body);
        }

        try {
            /** @var mixed $decoded */
            $decoded = json_decode($response->body, true, 512, JSON_THROW_ON_ERROR);
        } catch (\JsonException $e) {
            throw new InvalidResponseException('could not decode flag list: ' . $e->getMessage(), 0, $e);
        }

        if (!is_array($decoded)) {
            throw new InvalidResponseException('expected a JSON array of flags');
        }

        $flags = [];
        foreach ($decoded as $item) {
            if (is_array($item)) {
                /** @var array<string, mixed> $item */
                $flags[] = $item;
            }
        }

        return ['flags' => $flags, 'environment' => self::scopedEnvironment($response->header(self::ENVIRONMENT_HEADER))];
    }

    /** An environment key, or null for `*`, blank or a missing header. */
    public static function scopedEnvironment(?string $header): ?string
    {
        $value = $header === null ? '' : trim($header);

        return $value === '' || $value === '*' ? null : $value;
    }
}
