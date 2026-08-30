namespace Flagpole;

/// <summary>
/// Thrown by <see cref="FlagpoleClient.StartAsync"/> and <see cref="FlagpoleClient.RefreshAsync"/>
/// when a fetch fails. Reads (<see cref="FlagpoleClient.IsEnabled"/>) never throw — they fall back.
/// </summary>
public abstract class FlagpoleException : Exception
{
    private protected FlagpoleException(string message, Exception? innerException = null)
        : base(message, innerException)
    {
    }

    /// <summary>The API responded with a non-2xx status.</summary>
    public sealed class Api : FlagpoleException
    {
        public Api(int statusCode, string body)
            : base($"Flagpole API returned {statusCode}")
        {
            StatusCode = statusCode;
            Body = body;
        }

        public int StatusCode { get; }

        public string Body { get; }
    }

    /// <summary>The response could not be decoded into the expected shape.</summary>
    public sealed class InvalidResponse : FlagpoleException
    {
        public InvalidResponse(string message, Exception? innerException = null)
            : base(message, innerException)
        {
        }
    }

    /// <summary>A transport-level failure (no connection, timeout, TLS, …).</summary>
    public sealed class Transport : FlagpoleException
    {
        public Transport(string message, Exception? innerException = null)
            : base(message, innerException)
        {
        }
    }
}
