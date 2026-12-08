<?php

declare(strict_types=1);

namespace Flagpole\Transport;

final class TransportResponse
{
    /**
     * @param array<string, string> $headers response headers, names lower-cased
     */
    public function __construct(
        public readonly int $statusCode,
        public readonly string $body,
        public readonly array $headers = [],
    ) {
    }

    /** The value of header `$name` (case-insensitive), or null. */
    public function header(string $name): ?string
    {
        return $this->headers[strtolower($name)] ?? null;
    }
}
