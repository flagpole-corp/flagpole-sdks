package dev.useflagpole.internal

import dev.useflagpole.FeatureFlag
import dev.useflagpole.FlagpoleException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The flags of one fetch, plus the API key's environment when the key is scoped to one
 * (`null` for a legacy project-wide key or an API without the header).
 */
internal data class FlagSet(
    val flags: List<FeatureFlag>,
    val environment: String?,
)

/** Minimal REST client for the Flagpole SDK endpoint. */
internal class ApiClient(
    private val apiKey: String,
    baseUrl: String,
    private val transport: FlagTransport,
    private val json: Json,
) {
    private val endpoint = baseUrl.trimEnd('/') + "/api/feature-flags/sdk"
    private val flagListSerializer = ListSerializer(FeatureFlag.serializer())

    /** `GET /api/feature-flags/sdk`, optionally filtered server-side by [environments]. */
    suspend fun fetchFlags(environments: List<String>?): FlagSet {
        val url =
            if (environments.isNullOrEmpty()) {
                endpoint
            } else {
                "$endpoint?environments=${environments.joinToString(",")}"
            }

        val response =
            try {
                transport.get(url, mapOf("x-api-key" to apiKey, "Accept" to "application/json"))
            } catch (error: FlagpoleException) {
                throw error
            } catch (error: Exception) {
                throw FlagpoleException.Transport(error.message ?: "request failed", error)
            }

        if (response.statusCode !in 200..299) {
            throw FlagpoleException.Api(response.statusCode, response.body)
        }

        val flags =
            try {
                json.decodeFromString(flagListSerializer, response.body)
            } catch (error: Exception) {
                throw FlagpoleException.InvalidResponse("could not decode flag list: ${error.message}")
            }
        return FlagSet(flags, scopedEnvironment(response.header(ENVIRONMENT_HEADER)))
    }

    internal companion object {
        /** Response header naming the API key's environment (spec/evaluation.md). */
        const val ENVIRONMENT_HEADER: String = "X-Flagpole-Environment"

        /** An environment key, or `null` for `*`, blank or a missing header. */
        fun scopedEnvironment(header: String?): String? {
            val value = header?.trim().orEmpty()
            return if (value.isEmpty() || value == "*") null else value
        }
    }
}
