package dev.useflagpole;

/**
 * Thrown by {@link FlagpoleClient#start()} and {@link FlagpoleClient#refresh()} when a fetch fails.
 *
 * <p>Unchecked — reads ({@link FlagpoleClient#isEnabled}) never throw, they fall back.
 */
public sealed class FlagpoleException extends RuntimeException {

  FlagpoleException(String message) {
    super(message);
  }

  FlagpoleException(String message, Throwable cause) {
    super(message, cause);
  }

  /** The API responded with a non-2xx status. */
  public static final class Api extends FlagpoleException {
    private final int statusCode;
    private final String body;

    public Api(int statusCode, String body) {
      super("Flagpole API returned " + statusCode);
      this.statusCode = statusCode;
      this.body = body;
    }

    public int statusCode() {
      return statusCode;
    }

    public String body() {
      return body;
    }
  }

  /** The response could not be decoded into the expected shape. */
  public static final class InvalidResponse extends FlagpoleException {
    public InvalidResponse(String message, Throwable cause) {
      super(message, cause);
    }
  }

  /** A transport-level failure (no connection, timeout, TLS, ...). */
  public static final class Transport extends FlagpoleException {
    public Transport(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
