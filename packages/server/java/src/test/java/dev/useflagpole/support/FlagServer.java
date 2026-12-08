package dev.useflagpole.support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** A throwaway {@code /api/feature-flags/sdk} endpoint backed by the JDK HTTP server. */
public final class FlagServer implements AutoCloseable {

  private final HttpServer server;
  private volatile int status;
  private volatile String body;
  private final java.util.Map<String, String> responseHeaders =
      new java.util.concurrent.ConcurrentHashMap<>();

  public final List<String> requestUris = new CopyOnWriteArrayList<>();
  public final List<String> apiKeys = new CopyOnWriteArrayList<>();

  private FlagServer(int status, String body) throws IOException {
    this.status = status;
    this.body = body;
    this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/feature-flags/sdk",
        exchange -> {
          requestUris.add(exchange.getRequestURI().toString());
          apiKeys.add(String.valueOf(exchange.getRequestHeaders().getFirst("x-api-key")));
          responseHeaders.forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
          byte[] bytes = this.body.getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(this.status, bytes.length);
          try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
          }
        });
    server.start();
  }

  public static FlagServer serving(String body) throws IOException {
    return new FlagServer(200, body);
  }

  public static FlagServer serving(int status, String body) throws IOException {
    return new FlagServer(status, body);
  }

  public void setResponse(int status, String body) {
    this.status = status;
    this.body = body;
  }

  public void setHeader(String name, String value) {
    responseHeaders.put(name, value);
  }

  public String url() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
