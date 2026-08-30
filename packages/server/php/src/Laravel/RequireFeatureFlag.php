<?php

declare(strict_types=1);

namespace Flagpole\Laravel;

use Closure;
use Flagpole\FlagpoleClient;
use Illuminate\Http\Request;
use Symfony\Component\HttpKernel\Exception\HttpException;

/**
 * Route middleware: `->middleware('feature:beta-access')` (404 when off) or
 * `->middleware('feature:beta-access,403')` to pick the status.
 */
final class RequireFeatureFlag
{
    public function __construct(private readonly FlagpoleClient $client)
    {
    }

    public function handle(Request $request, Closure $next, string $flag, int|string $status = 404): mixed
    {
        if ($this->client->isEnabled($flag)) {
            return $next($request);
        }

        throw new HttpException((int) $status);
    }
}
