package dev.useflagpole.internal

import dev.useflagpole.FeatureFlag
import dev.useflagpole.FlagpoleException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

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
    suspend fun fetchFlags(environments: List<String>?): List<FeatureFlag> {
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

        return try {
            json.decodeFromString(flagListSerializer, response.body)
        } catch (error: Exception) {
            throw FlagpoleException.InvalidResponse("could not decode flag list: ${error.message}")
        }
    }
}
