<?php

declare(strict_types=1);

namespace Flagpole\Transport;

use Flagpole\Exception\TransportException;

/** Default transport built on the cURL extension (no Composer dependency). */
final class CurlTransport implements Transport
{
    public function __construct(private readonly int $timeout = 10)
    {
    }

    public function get(string $url, array $headers): TransportResponse
    {
        $handle = curl_init($url);
        if ($handle === false) {
            throw new TransportException('could not initialise a cURL handle');
        }

        $headerLines = [];
        foreach ($headers as $name => $value) {
            $headerLines[] = $name . ': ' . $value;
        }

        curl_setopt_array($handle, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_HTTPHEADER => $headerLines,
            CURLOPT_TIMEOUT => $this->timeout,
            CURLOPT_CONNECTTIMEOUT => $this->timeout,
            CURLOPT_FOLLOWLOCATION => true,
        ]);

        $body = curl_exec($handle);
        if ($body === false) {
            $error = curl_error($handle);
            curl_close($handle);

            throw new TransportException($error !== '' ? $error : 'request failed');
        }

        $status = curl_getinfo($handle, CURLINFO_RESPONSE_CODE);
        curl_close($handle);

        return new TransportResponse((int) $status, is_string($body) ? $body : '');
    }
}
