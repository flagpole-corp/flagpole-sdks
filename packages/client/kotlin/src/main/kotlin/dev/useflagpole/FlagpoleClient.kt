package dev.useflagpole

import dev.useflagpole.internal.ApiClient
import dev.useflagpole.internal.FlagTransport
import dev.useflagpole.internal.HttpUrlConnectionTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.time.Duration

/**
 * Loads feature flags from Flagpole, keeps them fresh by polling, and evaluates
 * them with environment targeting.
 *
 * State is exposed as [StateFlow]s so Compose (`collectAsState`) and plain
 * coroutine code both re-render on change. [isEnabled] is a synchronous
 * in-memory read with no I/O, safe on hot paths.
 *
 * ```kotlin
 * val client = FlagpoleClient(apiKey = "fp_live_…")
 * client.start()
 * if (client.isEnabled("new-checkout")) { /* … */ }
 * ```
 *
 * ## Updates are by polling, not streaming
 *
 * Unlike the React / React Native / Flutter SDKs, this client does not hold a
 * WebSocket. [start] fetches once, then re-fetches every
 * [FlagpoleConfig.pollInterval] (default 30s). A flag change takes up to one
 * interval to reach the app; lower the interval or call [refresh] after a known
 * change.
 *
 * Call [close] when done — it stops polling and cancels the internal scope.
 */
public class FlagpoleClient internal constructor(
    apiKey: String,
    private val config: FlagpoleConfig,
    transport: FlagTransport,
) {
    public constructor(
        apiKey: String,
        config: FlagpoleConfig = FlagpoleConfig(),
    ) : this(
        apiKey = apiKey,
        config = config,
        transport = HttpUrlConnectionTransport(config.requestTimeout),
    )

    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    private val api = ApiClient(apiKey, config.resolvedBaseUrl, transport, json)
    private val environmentFilter = config.environments

    /** From `X-Flagpole-Environment`: replaces the configured environments when set. */
    @Volatile
    private var serverEnvironment: String? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val mutableFlags = MutableStateFlow<Map<String, FeatureFlag>>(emptyMap())
    private val mutableLoading = MutableStateFlow(false)
    private val mutableError = MutableStateFlow<FlagpoleException?>(null)
    private val mutableStarted = MutableStateFlow(false)

    /** Every loaded flag, keyed by [FeatureFlag.name]. */
    public val flags: StateFlow<Map<String, FeatureFlag>> = mutableFlags.asStateFlow()

    /** `true` while a fetch is in flight. */
    public val isLoading: StateFlow<Boolean> = mutableLoading.asStateFlow()

    /** The error from the most recent fetch, or `null` if it succeeded. */
    public val lastError: StateFlow<FlagpoleException?> = mutableError.asStateFlow()

    /** Whether [start] has completed at least once. */
    public val isStarted: StateFlow<Boolean> = mutableStarted.asStateFlow()

    private var pollJob: Job? = null

    /**
     * Fetches the initial flag set, then starts polling.
     *
     * Throws if the first fetch fails — the client stays usable and keeps
     * polling, and [isEnabled] returns fallbacks until a later fetch succeeds.
     * Calling `start()` again just triggers a [refresh].
     */
    public suspend fun start() {
        if (pollJob != null) {
            refresh()
            return
        }
        try {
            refresh()
        } finally {
            mutableStarted.value = true
            if (config.pollInterval > Duration.ZERO) {
                pollJob =
                    scope.launch {
                        while (isActive) {
                            delay(config.pollInterval)
                            try {
                                refresh()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                // failure is recorded on lastError; keep polling
                            }
                        }
                    }
            }
        }
    }

    /** Re-fetches every flag now. Records [lastError] and rethrows on failure. */
    public suspend fun refresh() {
        mutableLoading.value = true
        try {
            val loaded = api.fetchFlags(environmentFilter)
            serverEnvironment = loaded.environment
            mutableFlags.value = loaded.flags.filter(::matchesEnvironment).associateBy { it.name }
            mutableError.value = null
        } catch (error: FlagpoleException) {
            mutableError.value = error
            throw error
        } finally {
            mutableLoading.value = false
        }
    }

    /**
     * Whether [name] is on for this client's environments.
     *
     * Returns the configured fallback (default `false`) for an unknown flag, a
     * disabled flag, or a flag whose environments do not intersect
     * [FlagpoleConfig.environments]. Never throws.
     */
    public fun isEnabled(name: String): Boolean {
        val flag = mutableFlags.value[name] ?: return config.fallbacks[name] ?: false
        return flag.isEnabled && matchesEnvironment(flag)
    }

    /** The full [FeatureFlag] for [name], or `null` if it is not loaded. */
    public fun flag(name: String): FeatureFlag? = mutableFlags.value[name]

    /** A snapshot of every loaded flag. */
    public fun allFlags(): Map<String, FeatureFlag> = mutableFlags.value

    /**
     * A [Flow] of whether [name] is enabled, updating as polls change the flag
     * set. Collect it with `collectAsState` in Compose.
     */
    public fun featureFlagFlow(name: String): Flow<Boolean> = flags.map { isEnabled(name) }.distinctUntilChanged()

    /** Stops polling and cancels the internal coroutine scope. Create a new client to restart. */
    public fun close() {
        pollJob?.cancel()
        pollJob = null
        scope.cancel()
        mutableStarted.value = false
    }

    /**
     * The environments this client evaluates for: the API key's environment when the
     * server reports one (`X-Flagpole-Environment`), otherwise [FlagpoleConfig.environments]
     * (`null` means all).
     */
    public val environments: List<String>?
        get() = serverEnvironment?.let { listOf(it) } ?: environmentFilter

    private fun matchesEnvironment(flag: FeatureFlag): Boolean {
        if (flag.environments.isEmpty()) return true
        val filter = environments ?: return true
        if (filter.isEmpty()) return true
        return flag.environments.any { it in filter }
    }
}
