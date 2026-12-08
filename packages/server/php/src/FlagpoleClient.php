<?php

declare(strict_types=1);

namespace Flagpole;

use Flagpole\Exception\FlagpoleException;
use Flagpole\Internal\ApiClient;
use Flagpole\Transport\CurlTransport;
use Flagpole\Transport\Transport;
use Psr\SimpleCache\CacheInterface;

/**
 * Loads feature flags from Flagpole and evaluates them with environment targeting.
 *
 * ## Updates are by polling, not streaming
 *
 * Unlike the Node SDK, this client does not hold a WebSocket, and PHP requests are
 * short-lived. Instead the flag set is cached (pass a PSR-16 cache; the Laravel
 * integration wires one for you) for {@see FlagpoleConfig::$cacheTtl} seconds — one
 * request per TTL window refetches, the rest read the cache. Without a cache every
 * {@see initialize()} refetches. Call {@see refresh()} to force a fetch.
 */
final class FlagpoleClient
{
    private const CACHE_KEY = 'flagpole.flags';

    private readonly ApiClient $api;

    /** @var array<string, FeatureFlag>|null */
    private ?array $flags = null;

    private ?FlagpoleException $lastError = null;

    /** From X-Flagpole-Environment: replaces the configured environments when set. */
    private ?string $serverEnvironment = null;

    private bool $initialized = false;

    public function __construct(
        private readonly FlagpoleConfig $config,
        private readonly ?CacheInterface $cache = null,
        ?Transport $transport = null,
    ) {
        $this->api = new ApiClient(
            $config->apiKey,
            $config->resolvedBaseUrl(),
            $transport ?? new CurlTransport($config->requestTimeout),
        );
    }

    /**
     * Loads the flag set (from cache if fresh, otherwise the API).
     *
     * Throws if a fetch is needed and fails. {@see isEnabled()} returns fallbacks
     * until a later load succeeds.
     *
     * @throws FlagpoleException
     */
    public function initialize(): void
    {
        $this->load(force: false);
        $this->initialized = true;
    }

    /**
     * Forces a fetch from the API and refreshes the cache.
     *
     * @throws FlagpoleException
     */
    public function refresh(): void
    {
        $this->load(force: true);
        $this->initialized = true;
    }

    /**
     * Whether `$name` is on for this client's environments. Returns the configured
     * fallback (default `false`) for an unknown, disabled, or non-matching flag.
     * Never throws.
     */
    public function isEnabled(string $name): bool
    {
        $this->ensureLoaded();
        $flag = $this->flags[$name] ?? null;

        if ($flag === null) {
            return $this->config->fallbacks[$name] ?? false;
        }

        return $flag->isEnabled && $this->matchesEnvironment($flag);
    }

    /** The full flag for `$name`, or `null` if it is not loaded. */
    public function flag(string $name): ?FeatureFlag
    {
        $this->ensureLoaded();

        return $this->flags[$name] ?? null;
    }

    /** @return array<string, FeatureFlag> a snapshot of every loaded flag */
    public function allFlags(): array
    {
        $this->ensureLoaded();

        return $this->flags ?? [];
    }

    public function isInitialized(): bool
    {
        return $this->initialized;
    }

    /** The error from the most recent implicit load, or `null`. */
    public function lastError(): ?FlagpoleException
    {
        return $this->lastError;
    }

    private function ensureLoaded(): void
    {
        if ($this->flags !== null) {
            return;
        }

        try {
            $this->load(force: false);
        } catch (FlagpoleException $e) {
            $this->lastError = $e;
            $this->flags = [];
        }
    }

    private function load(bool $force): void
    {
        $loaded = null;

        if (!$force && $this->cache !== null) {
            $cached = $this->cache->get(self::CACHE_KEY);
            if (is_array($cached) && isset($cached['flags']) && is_array($cached['flags'])) {
                /** @var array{flags: list<array<string, mixed>>, environment: string|null} $cached */
                $loaded = $cached;
            } elseif (is_array($cached) && array_is_list($cached)) {
                // entry written by an older SDK version: flags only
                /** @var list<array<string, mixed>> $cached */
                $loaded = ['flags' => $cached, 'environment' => null];
            }
        }

        if ($loaded === null) {
            $loaded = $this->api->fetchFlags($this->config->environments);
            $this->cache?->set(self::CACHE_KEY, $loaded, $this->config->cacheTtl);
        }

        $this->serverEnvironment = $loaded['environment'] ?? null;

        $indexed = [];
        foreach ($loaded['flags'] as $item) {
            $flag = FeatureFlag::fromArray($item);
            if ($this->matchesEnvironment($flag)) {
                $indexed[$flag->name] = $flag;
            }
        }

        $this->flags = $indexed;
        $this->lastError = null;
    }

    /**
     * The environments this client evaluates for: the API key's environment when the
     * server reports one (X-Flagpole-Environment), otherwise the configured list (null = all).
     *
     * @return list<string>|null
     */
    public function environments(): ?array
    {
        return $this->serverEnvironment !== null ? [$this->serverEnvironment] : $this->config->environments;
    }

    private function matchesEnvironment(FeatureFlag $flag): bool
    {
        if ($flag->environments === []) {
            return true;
        }

        $filter = $this->environments();
        if ($filter === null || $filter === []) {
            return true;
        }

        return array_intersect($flag->environments, $filter) !== [];
    }
}
