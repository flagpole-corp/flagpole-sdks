<?php

declare(strict_types=1);

namespace Flagpole;

/**
 * The Flagpole backend a client talks to. Distinct from the *flag* environments
 * in {@see FlagpoleConfig::$environments}, which filter which flags are loaded.
 */
enum FlagpoleEnvironment: string
{
    case Development = 'development';
    case Staging = 'staging';
    case Production = 'production';

    /** The REST base URL for this environment. */
    public function apiBaseUrl(): string
    {
        return match ($this) {
            self::Development => 'http://localhost:5000',
            self::Staging => 'https://api.staging.useflagpole.dev',
            self::Production => 'https://useflagpole-api.onrender.com',
        };
    }
}
