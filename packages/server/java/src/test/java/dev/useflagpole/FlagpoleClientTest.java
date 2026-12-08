package dev.useflagpole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.useflagpole.support.FlagServer;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlagpoleClientTest {

  private static final String SAMPLE =
      """
      [
        { "_id": "1", "name": "new-checkout", "isEnabled": true, "environments": [] },
        { "_id": "2", "name": "legacy-banner", "isEnabled": false, "environments": [] },
        { "_id": "3", "name": "staging-only", "isEnabled": true, "environments": ["staging"] }
      ]
      """;

  private FlagpoleClient client(FlagServer server, FlagpoleConfig.Builder config) {
    return new FlagpoleClient(
        "test-key", config.baseUrlOverride(server.url()).pollInterval(Duration.ZERO).build());
  }

  private FlagpoleConfig.Builder config() {
    return FlagpoleConfig.builder();
  }

  @Test
  void startLoadsEnabledFlags() throws Exception {
    try (FlagServer server = FlagServer.serving(SAMPLE);
        FlagpoleClient c = client(server, config())) {
      c.start();
      assertTrue(c.isStarted());
      assertTrue(c.isEnabled("new-checkout"));
      assertEquals("1", c.flag("new-checkout").orElseThrow().id());
    }
  }

  @Test
  void disabledFlagIsFalse() throws Exception {
    try (FlagServer server = FlagServer.serving(SAMPLE);
        FlagpoleClient c = client(server, config())) {
      c.start();
      assertFalse(c.isEnabled("legacy-banner"));
    }
  }

  @Test
  void unknownFlagUsesFallback() throws Exception {
    try (FlagServer server = FlagServer.serving(SAMPLE);
        FlagpoleClient c = client(server, config().fallback("missing", true))) {
      c.start();
      assertTrue(c.isEnabled("missing"));
      assertFalse(c.isEnabled("also-missing"));
    }
  }

  @Test
  void environmentTargeting() throws Exception {
    try (FlagServer server = FlagServer.serving(SAMPLE);
        FlagpoleClient prod = client(server, config().environments(List.of("production")))) {
      prod.start();
      assertFalse(prod.isEnabled("staging-only"));
      assertTrue(prod.flag("staging-only").isEmpty());
    }

    try (FlagServer server = FlagServer.serving(SAMPLE);
        FlagpoleClient staging = client(server, config().environments(List.of("staging")))) {
      staging.start();
      assertTrue(staging.isEnabled("staging-only"));
      assertTrue(staging.isEnabled("new-checkout"));
    }
  }

  @Test
  void startThrowsOnApiErrorButClientStaysUsable() throws Exception {
    try (FlagServer server = FlagServer.serving(401, "nope");
        FlagpoleClient c = client(server, config())) {
      FlagpoleException.Api error = assertThrows(FlagpoleException.Api.class, c::start);
      assertEquals(401, error.statusCode());
      assertFalse(c.isEnabled("new-checkout"));
    }
  }

  @Test
  void refreshPicksUpChanges() throws Exception {
    try (FlagServer server = FlagServer.serving(SAMPLE);
        FlagpoleClient c = client(server, config())) {
      c.start();
      assertTrue(c.isEnabled("new-checkout"));

      server.setResponse(
          200, "[{ \"_id\": \"1\", \"name\": \"new-checkout\", \"isEnabled\": false, \"environments\": [] }]");
      c.refresh();
      assertFalse(c.isEnabled("new-checkout"));
    }
  }

  @Test
  void sendsApiKeyHeaderAndEnvironmentsQuery() throws Exception {
    try (FlagServer server = FlagServer.serving("[]");
        FlagpoleClient c =
            client(server, config().environments(List.of("production", "staging")))) {
      c.start();

      assertEquals("test-key", server.apiKeys.get(0));
      String uri = server.requestUris.get(0);
      assertTrue(uri.startsWith("/api/feature-flags/sdk"));
      assertTrue(uri.contains("environments=production%2Cstaging"));
    }
  }

  private static final String SCOPED =
      """
      [
        { "_id": "1", "name": "sit-only", "isEnabled": true, "environments": ["sit1"] },
        { "_id": "2", "name": "prod-only", "isEnabled": true, "environments": ["production"] }
      ]
      """;

  @Test
  void keyEnvironmentReplacesConfiguredEnvironments() throws Exception {
    try (FlagServer server = FlagServer.serving(SCOPED);
        FlagpoleClient c = client(server, config().environments(List.of("production")))) {
      server.setHeader("X-Flagpole-Environment", "sit1");
      c.start();

      assertEquals(List.of("sit1"), c.environments());
      assertTrue(c.isEnabled("sit-only"));
      assertFalse(c.isEnabled("prod-only"));
    }
  }

  @Test
  void legacyKeyKeepsConfiguredEnvironments() throws Exception {
    try (FlagServer server = FlagServer.serving(SCOPED);
        FlagpoleClient c = client(server, config().environments(List.of("production")))) {
      server.setHeader("X-Flagpole-Environment", "*");
      c.start();

      assertEquals(List.of("production"), c.environments());
      assertFalse(c.isEnabled("sit-only"));
      assertTrue(c.isEnabled("prod-only"));
    }
  }
}
