package dev.useflagpole.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.useflagpole.FlagpoleClient;
import dev.useflagpole.FlagpoleConfig;
import dev.useflagpole.internal.FlagTransport;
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

  private FlagpoleClient client(String json) {
    FlagTransport transport = (url, headers) -> new FlagTransport.Response(200, json);
    FlagpoleClient c =
        new FlagpoleClient(
            "k",
            FlagpoleConfig.builder()
                .baseUrlOverride("https://example.test")
                .pollInterval(Duration.ZERO)
                .build(),
            transport);
    c.start();
    return c;
  }

  private HandlerMethod handler(String method) throws NoSuchMethodException {
    return new HandlerMethod(new Controller(), Controller.class.getMethod(method));
  }

  @Test
  void blocksWhenFlagOff() throws Exception {
    try (FlagpoleClient c =
        client("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":false,\"environments\":[]}]")) {
      MockHttpServletResponse response = new MockHttpServletResponse();
      boolean proceed =
          new FeatureFlagInterceptor(c)
              .preHandle(new MockHttpServletRequest(), response, handler("beta"));

      assertFalse(proceed);
      assertEquals(404, response.getStatus());
    }
  }

  @Test
  void allowsWhenFlagOn() throws Exception {
    try (FlagpoleClient c =
        client("[{\"_id\":\"1\",\"name\":\"beta\",\"isEnabled\":true,\"environments\":[]}]")) {
      boolean proceed =
          new FeatureFlagInterceptor(c)
              .preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), handler("beta"));

      assertTrue(proceed);
    }
  }

  @Test
  void ignoresUnannotatedHandlers() throws Exception {
    try (FlagpoleClient c = client("[]")) {
      boolean proceed =
          new FeatureFlagInterceptor(c)
              .preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), handler("open"));

      assertTrue(proceed);
    }
  }
}
