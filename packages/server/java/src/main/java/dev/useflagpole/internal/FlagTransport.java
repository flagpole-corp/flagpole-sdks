package dev.useflagpole.internal;

import java.util.Map;

/** The HTTP seam {@link ApiClient} uses. Swapped for a fake in tests. */
public interface FlagTransport {

  Response get(String url, Map<String, String> headers);

  record Response(int statusCode, String body) {}
}
