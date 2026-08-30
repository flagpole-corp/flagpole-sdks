package dev.useflagpole.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.useflagpole.FlagpoleClient;
import dev.useflagpole.FlagpoleConfig;
import dev.useflagpole.support.FlagServer;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

class FeatureFlagInterceptorTest {

  static class Controller {
    @RequireFeatureFlag("beta")
    public String beta() {
      return "ok";
    }

    public String open() {
      return "ok";
    }
  }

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

  private HandlerMethod handler(String method) throws NoSuchMethodException {
    return new HandlerMethod(new Controller(), Controller.class.getMethod(method));
  }

  @Test
  void blocksWhenFlagOff() throws Exception {
    try (FlagServer server =
            FlagServer.serving("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":false,\"environments\":[]}]");
        FlagpoleClient client = started(server)) {
      MockHttpServletResponse response = new MockHttpServletResponse();

      boolean proceed =
          new FeatureFlagInterceptor(client)
              .preHandle(new MockHttpServletRequest(), response, handler("beta"));

      assertFalse(proceed);
      assertEquals(404, response.getStatus());
    }
  }

  @Test
  void allowsWhenFlagOn() throws Exception {
    try (FlagServer server =
            FlagServer.serving("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":true,\"environments\":[]}]");
        FlagpoleClient client = started(server)) {
      boolean proceed =
          new FeatureFlagInterceptor(client)
              .preHandle(
                  new MockHttpServletRequest(), new MockHttpServletResponse(), handler("beta"));

      assertTrue(proceed);
    }
  }

  @Test
  void ignoresUnannotatedHandlers() throws Exception {
    try (FlagServer server = FlagServer.serving("[]");
        FlagpoleClient client = started(server)) {
      boolean proceed =
          new FeatureFlagInterceptor(client)
              .preHandle(
                  new MockHttpServletRequest(), new MockHttpServletResponse(), handler("open"));

      assertTrue(proceed);
    }
  }
}
