<?php

declare(strict_types=1);

namespace Flagpole\Tests\Support;

use Flagpole\Transport\Transport;
use Flagpole\Transport\TransportResponse;

final class FakeTransport implements Transport
{
    /** @var list<string> */
    public array $requestedUrls = [];

    /** @var list<array<string, string>> */
    public array $sentHeaders = [];

    /**
     * @param array<string, string> $headers response headers, names lower-cased
     */
    public function __construct(
        private string $body,
        private int $status = 200,
        private array $headers = [],
    ) {
    }

    public function respondWith(int $status, string $body): void
    {
        $this->status = $status;
        $this->body = $body;
    }

    public function get(string $url, array $headers): TransportResponse
    {
        $this->requestedUrls[] = $url;
        $this->sentHeaders[] = $headers;

        return new TransportResponse($this->status, $this->body, $this->headers);
    }
}
