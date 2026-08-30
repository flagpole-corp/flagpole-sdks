<?php

declare(strict_types=1);

namespace Flagpole\Exception;

/** A transport-level failure (no connection, timeout, TLS, ...). */
final class TransportException extends FlagpoleException
{
}
