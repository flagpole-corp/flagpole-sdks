package dev.useflagpole

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Options for a [FlagpoleClient].
 *
 * ```kotlin
 * val config = FlagpoleConfig(
 *     environments = listOf("production"),
 *     pollInterval = 15.seconds,
 *     fallbacks = mapOf("new-checkout" to false),
 * )
 * ```
 */
public data class FlagpoleConfig(
    /** Which Flagpole backend to talk to. */
    public val environment: FlagpoleEnvironment = FlagpoleEnvironment.PRODUCTION,
    /**
     * Flag environments to load and evaluate against. `null` loads every
     * environment. A flag with an empty environment list always applies.
     */
    public val environments: List<String>? = null,
    /**
     * How often to re-fetch the flag set. Default 30s. [Duration.ZERO] disables
     * polling — the flag set is then whatever [FlagpoleClient.start] loaded plus
     * any manual [FlagpoleClient.refresh].
     *
     * The Kotlin SDK **polls**; it does not hold a WebSocket.
     */
    public val pollInterval: Duration = 30.seconds,
    /** Per-request timeout. Default 10s. */
    public val requestTimeout: Duration = 10.seconds,
    /** Value returned by [FlagpoleClient.isEnabled] for a flag that isn't loaded. */
    public val fallbacks: Map<String, Boolean> = emptyMap(),
    /** Overrides the REST base URL derived from [environment]. For tests and self-hosting. */
    public val baseUrlOverride: String? = null,
) {
    internal val resolvedBaseUrl: String
        get() = baseUrlOverride ?: environment.apiBaseUrl
}
