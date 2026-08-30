package dev.useflagpole

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A single feature flag as returned by the Flagpole API.
 *
 * [createdAt] and [updatedAt] are the raw ISO-8601 strings from the API; parse
 * them with `java.time.Instant.parse(...)` if you need a timestamp.
 */
@Serializable
public data class FeatureFlag(
    @SerialName("_id") public val id: String = "",
    public val name: String = "",
    public val description: String = "",
    /** Raw switch — prefer [FlagpoleClient.isEnabled], which also applies targeting. */
    public val isEnabled: Boolean = false,
    public val project: String = "",
    public val organization: String = "",
    /** Targeting rules (percentage rollouts, user rules, …); shape is intentionally loose. */
    public val conditions: JsonObject = JsonObject(emptyMap()),
    /** Environments this flag applies to. Empty means "all". */
    public val environments: List<String> = emptyList(),
    public val createdAt: String? = null,
    public val updatedAt: String? = null,
)
