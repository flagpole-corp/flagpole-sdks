package dev.useflagpole

import dev.useflagpole.internal.FlagTransport

/** A [FlagTransport] backed by a caller-supplied handler. Records every request. */
internal class FakeTransport(
    private var handler: (String) -> FlagTransport.Response,
) : FlagTransport {
    val requestedUrls: MutableList<String> = mutableListOf()
    val sentHeaders: MutableList<Map<String, String>> = mutableListOf()

    override suspend fun get(
        url: String,
        headers: Map<String, String>,
    ): FlagTransport.Response {
        requestedUrls += url
        sentHeaders += headers
        return handler(url)
    }

    fun respondWith(handler: (String) -> FlagTransport.Response) {
        this.handler = handler
    }

    companion object {
        fun json(
            body: String,
            status: Int = 200,
            headers: Map<String, String> = emptyMap(),
        ): FakeTransport = FakeTransport { FlagTransport.Response(status, body, headers) }
    }
}
