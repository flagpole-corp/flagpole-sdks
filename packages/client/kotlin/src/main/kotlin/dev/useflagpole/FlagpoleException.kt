package dev.useflagpole

/**
 * Thrown by [FlagpoleClient.start] and [FlagpoleClient.refresh] when a fetch
 * fails. Reads ([FlagpoleClient.isEnabled]) never throw — they fall back.
 */
public sealed class FlagpoleException(message: String, cause: Throwable? = null) :
    Exception(message, cause) {

    /** The API responded with a non-2xx status. */
    public class Api(
        public val statusCode: Int,
        public val body: String,
    ) : FlagpoleException("Flagpole API returned $statusCode")

    /** The response could not be decoded into the expected shape. */
    public class InvalidResponse(message: String) : FlagpoleException(message)

    /** A transport-level failure (no connection, timeout, TLS, …). */
    public class Transport(message: String, cause: Throwable?) : FlagpoleException(message, cause)
}
