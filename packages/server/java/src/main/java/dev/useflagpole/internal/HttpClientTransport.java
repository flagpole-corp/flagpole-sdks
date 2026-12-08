package dev.useflagpole.internal;

import dev.useflagpole.FlagpoleException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Transport built on the JDK {@link HttpClient} (Java 11+, no dependency). */
public final class HttpClientTransport implements FlagTransport {

  private final HttpClient httpClient;
  private final Duration requestTimeout;

  public HttpClientTransport(Duration requestTimeout) {
    this.requestTimeout = requestTimeout;
    this.httpClient =
        HttpClient.newBuilder().connectTimeout(requestTimeout).followRedirects(HttpClient.Redirect.NORMAL).build();
  }

  @Override
  public Response get(String url, Map<String, String> headers) {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create(url)).timeout(requestTimeout).GET();
    headers.forEach(request::header);
    try {
      HttpResponse<String> response =
          httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
      return new Response(response.statusCode(), response.body(), response.headers().map());
    } catch (IOException e) {
      throw new FlagpoleException.Transport(
          e.getMessage() == null ? "request failed" : e.getMessage(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new FlagpoleException.Transport("request interrupted", e);
    }
  }
}
