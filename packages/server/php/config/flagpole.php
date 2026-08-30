<?php

declare(strict_types=1);

return [
    /*
    | API key from the Flagpole dashboard.
    */
    'api_key' => env('FLAGPOLE_API_KEY', ''),

    /*
    | Which backend to talk to: development | staging | production.
    */
    'environment' => env('FLAGPOLE_ENVIRONMENT', 'production'),

    /*
    | Comma-separated flag environments to load and evaluate against.
    | Empty means "all".
    */
    'environments' => array_values(array_filter(array_map(
        'trim',
        explode(',', (string) env('FLAGPOLE_ENVIRONMENTS', '')),
    ))),

    /*
    | Seconds a cached flag set stays fresh before the next request refetches.
    */
    'cache_ttl' => (int) env('FLAGPOLE_CACHE_TTL', 30),

    /*
    | Per-request HTTP timeout, in seconds.
    */
    'request_timeout' => (int) env('FLAGPOLE_REQUEST_TIMEOUT', 10),

    /*
    | Fallback values for flags that fail to load, e.g. ['new-checkout' => false].
    */
    'fallbacks' => [],
];
