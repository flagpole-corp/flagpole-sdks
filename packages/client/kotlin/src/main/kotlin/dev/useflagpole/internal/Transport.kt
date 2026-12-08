package dev.useflagpole.internal

import dev.useflagpole.FlagpoleException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.time.Duration

/** The HTTP seam [ApiClient] uses. Swapped for a fake in tests. */
internal interface FlagTransport {
    suspend fun get(
        url: String,
        headers: Map<String, String>,
    ): Response

    data class Response(
        val statusCode: Int,
        val body: String,
        val headers: Map<String, String> = emptyMap(),
    ) {
        /** The value of header [name] (case-insensitive), or `null`. */
        fun header(name: String): String? =
            headers.entries
                .firstOrNull { it.key.equals(name, ignoreCase = true) }
                ?.value
    }
}

/** Zero-dependency transport built on [HttpURLConnection] (works on Android and the JVM). */
internal class HttpUrlConnectionTransport(private val timeout: Duration) : FlagTransport {
    override suspend fun get(
        url: String,
        headers: Map<String, String>,
    ): FlagTransport.Response =
        withContext(Dispatchers.IO) {
            val connection =
                (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = timeout.inWholeMilliseconds.toInt()
                    readTimeout = timeout.inWholeMilliseconds.toInt()
                    headers.forEach { (key, value) -> setRequestProperty(key, value) }
                }
            try {
                val status = connection.responseCode
                val stream =
                    if (status in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream ?: connection.inputStream
                    }
                val body = stream.bufferedReader().use { it.readText() }
                val responseHeaders =
                    connection.headerFields
                        .filterKeys { it != null }
                        .mapKeys { it.key!! }
                        .mapValues { it.value.firstOrNull().orEmpty() }
                FlagTransport.Response(status, body, responseHeaders)
            } catch (error: FlagpoleException) {
                throw error
            } catch (error: Exception) {
                throw FlagpoleException.Transport(error.message ?: "request failed", error)
            } finally {
                connection.disconnect()
            }
        }
}
