package dev.useflagpole.internal;

import java.util.List;
import java.util.Map;

/** The HTTP seam {@link ApiClient} uses. Swapped for a fake in tests. */
public interface FlagTransport {

  Response get(String url, Map<String, String> headers);

  record Response(int statusCode, String body, Map<String, List<String>> headers) {

    public Response(int statusCode, String body) {
      this(statusCode, body, Map.of());
    }

    /** The first value of header {@code name} (case-insensitive), or {@code null}. */
    public String header(String name) {
      for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
        if (name.equalsIgnoreCase(entry.getKey()) && !entry.getValue().isEmpty()) {
          return entry.getValue().get(0);
        }
      }
      return null;
    }
  }
}
