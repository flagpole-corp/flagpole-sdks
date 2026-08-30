package dev.useflagpole

/**
 * The Flagpole backend a client talks to.
 *
 * This selects the REST host. It is distinct from the *flag* environments passed
 * to [FlagpoleConfig.environments], which filter which flags are loaded.
 */
public enum class FlagpoleEnvironment(public val apiBaseUrl: String) {
    DEVELOPMENT("http://localhost:5000"),
    STAGING("https://api.staging.useflagpole.dev"),
    PRODUCTION("https://useflagpole-api.onrender.com"),
}

/** The recognised flag environment names. An unknown name simply never matches. */
public val flagpoleEnvironments: List<String> =
    FlagpoleEnvironment.entries.map { it.name.lowercase() }
