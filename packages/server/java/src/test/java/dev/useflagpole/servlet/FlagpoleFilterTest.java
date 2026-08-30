package dev.useflagpole.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.useflagpole.FlagpoleClient;
import dev.useflagpole.FlagpoleConfig;
import dev.useflagpole.internal.FlagTransport;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class FlagpoleFilterTest {

  private FlagpoleClient startedClient(String json) {
    FlagTransport transport = (url, headers) -> new FlagTransport.Response(200, json);
    FlagpoleClient client =
        new FlagpoleClient(
            "k",
            FlagpoleConfig.builder()
                .baseUrlOverride("https://example.test")
                .pollInterval(Duration.ZERO)
                .build(),
            transport);
    client.start();
    return client;
  }

  @Test
  void attachesClientToRequest() throws Exception {
    try (FlagpoleClient client = startedClient("[]")) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      MockHttpServletResponse response = new MockHttpServletResponse();
      MockFilterChain chain = new MockFilterChain();

      new FlagpoleFilter(client).doFilter(request, response, chain);

      assertSame(client, request.getAttribute(FlagpoleFilter.ATTRIBUTE));
      assertTrue(FlagpoleFilter.fromRequest(request).isPresent());
      assertSame(request, chain.getRequest());
    }
  }

  @Test
  void requireFlagFilterGatesWhenOff() throws Exception {
    try (FlagpoleClient client =
        startedClient("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":false,\"environments\":[]}]")) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      MockHttpServletResponse response = new MockHttpServletResponse();
      MockFilterChain chain = new MockFilterChain();

      new RequireFlagFilter(client, "beta").doFilter(request, response, chain);

      assertEquals(404, response.getStatus());
    }
  }

  @Test
  void requireFlagFilterPassesWhenOn() throws Exception {
    try (FlagpoleClient client =
        startedClient("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":true,\"environments\":[]}]")) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      MockHttpServletResponse response = new MockHttpServletResponse();
      MockFilterChain chain = new MockFilterChain();

      new RequireFlagFilter(client, "beta").doFilter(request, response, chain);

      assertEquals(200, response.getStatus());
      assertSame(request, chain.getRequest());
    }
  }
}
