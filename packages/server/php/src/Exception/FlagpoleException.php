<?php

declare(strict_types=1);

namespace Flagpole\Exception;

/**
 * Thrown by {@see \Flagpole\FlagpoleClient::initialize()} and
 * {@see \Flagpole\FlagpoleClient::refresh()} when a fetch fails. Reads
 * ({@see \Flagpole\FlagpoleClient::isEnabled()}) never throw — they fall back.
 */
abstract class FlagpoleException extends \RuntimeException
{
}
