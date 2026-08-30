package dev.useflagpole.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.useflagpole.FlagpoleClient;
import dev.useflagpole.FlagpoleConfig;
import dev.useflagpole.support.FlagServer;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class FlagpoleFilterTest {

  private FlagpoleClient started(FlagServer server) {
    FlagpoleClient client =
        new FlagpoleClient(
            "k",
            FlagpoleConfig.builder()
                .baseUrlOverride(server.url())
                .pollInterval(Duration.ZERO)
                .build());
    client.start();
    return client;
  }

  @Test
  void attachesClientToRequest() throws Exception {
    try (FlagServer server = FlagServer.serving("[]");
        FlagpoleClient client = started(server)) {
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
    try (FlagServer server =
            FlagServer.serving("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":false,\"environments\":[]}]");
        FlagpoleClient client = started(server)) {
      MockHttpServletResponse response = new MockHttpServletResponse();

      new RequireFlagFilter(client, "beta")
          .doFilter(new MockHttpServletRequest(), response, new MockFilterChain());

      assertEquals(404, response.getStatus());
    }
  }

  @Test
  void requireFlagFilterPassesWhenOn() throws Exception {
    try (FlagServer server =
            FlagServer.serving("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":true,\"environments\":[]}]");
        FlagpoleClient client = started(server)) {
      MockHttpServletResponse response = new MockHttpServletResponse();
      MockFilterChain chain = new MockFilterChain();

      new RequireFlagFilter(client, "beta")
          .doFilter(new MockHttpServletRequest(), response, chain);

      assertEquals(200, response.getStatus());
    }
  }
}
