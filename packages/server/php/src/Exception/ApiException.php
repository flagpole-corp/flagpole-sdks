<?php

declare(strict_types=1);

namespace Flagpole\Exception;

/** The API responded with a non-2xx status. */
final class ApiException extends FlagpoleException
{
    public function __construct(
        public readonly int $statusCode,
        public readonly string $body,
    ) {
        parent::__construct("Flagpole API returned {$statusCode}");
    }
}
