<?php

declare(strict_types=1);

namespace Flagpole\Laravel\Facades;

use Illuminate\Support\Facades\Facade;

/**
 * @method static bool isEnabled(string $name)
 * @method static \Flagpole\FeatureFlag|null flag(string $name)
 * @method static array<string, \Flagpole\FeatureFlag> allFlags()
 * @method static void initialize()
 * @method static void refresh()
 * @method static bool isInitialized()
 * @method static \Flagpole\Exception\FlagpoleException|null lastError()
 *
 * @see \Flagpole\FlagpoleClient
 */
final class Flagpole extends Facade
{
    protected static function getFacadeAccessor(): string
    {
        return \Flagpole\FlagpoleClient::class;
    }
}
