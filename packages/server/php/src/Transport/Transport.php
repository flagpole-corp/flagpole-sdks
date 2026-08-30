<?php

declare(strict_types=1);

namespace Flagpole\Transport;

/** The HTTP seam {@see \Flagpole\Internal\ApiClient} uses. Swap it to reuse an app's HTTP client, or for tests. */
interface Transport
{
    /**
     * @param array<string, string> $headers
     *
     * @throws \Flagpole\Exception\TransportException
     */
    public function get(string $url, array $headers): TransportResponse;
}
