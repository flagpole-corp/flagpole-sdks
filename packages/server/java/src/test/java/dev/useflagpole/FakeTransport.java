package dev.useflagpole;

import dev.useflagpole.internal.FlagTransport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** A {@link FlagTransport} backed by a caller-supplied handler. Records every request. */
final class FakeTransport implements FlagTransport {

  private volatile Function<String, Response> handler;
  final List<String> requestedUrls = new ArrayList<>();
  final List<Map<String, String>> sentHeaders = new ArrayList<>();

  FakeTransport(Function<String, Response> handler) {
    this.handler = handler;
  }

  static FakeTransport json(String body) {
    return json(200, body);
  }

  static FakeTransport json(int status, String body) {
    return new FakeTransport(url -> new Response(status, body));
  }

  void respondWith(Function<String, Response> handler) {
    this.handler = handler;
  }

  @Override
  public Response get(String url, Map<String, String> headers) {
    requestedUrls.add(url);
    sentHeaders.add(headers);
    return handler.apply(url);
  }
}
