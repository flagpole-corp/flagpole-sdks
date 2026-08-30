package dev.useflagpole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.useflagpole.internal.FlagTransport;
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

  private FlagpoleClient client(FakeTransport transport, FlagpoleConfig.Builder config) {
    return new FlagpoleClient(
        "test-key", config.baseUrlOverride("https://example.test").pollInterval(Duration.ZERO).build(), transport);
  }

  private FlagpoleConfig.Builder config() {
    return FlagpoleConfig.builder();
  }

  @Test
  void startLoadsEnabledFlags() {
    try (FlagpoleClient c = client(FakeTransport.json(SAMPLE), config())) {
      c.start();
      assertTrue(c.isStarted());
      assertTrue(c.isEnabled("new-checkout"));
      assertEquals("1", c.flag("new-checkout").orElseThrow().id());
    }
  }

  @Test
  void disabledFlagIsFalse() {
    try (FlagpoleClient c = client(FakeTransport.json(SAMPLE), config())) {
      c.start();
      assertFalse(c.isEnabled("legacy-banner"));
    }
  }

  @Test
  void unknownFlagUsesFallback() {
    try (FlagpoleClient c = client(FakeTransport.json(SAMPLE), config().fallback("missing", true))) {
      c.start();
      assertTrue(c.isEnabled("missing"));
      assertFalse(c.isEnabled("also-missing"));
    }
  }

  @Test
  void environmentTargeting() {
    try (FlagpoleClient prod =
        client(FakeTransport.json(SAMPLE), config().environments(List.of("production")))) {
      prod.start();
      assertFalse(prod.isEnabled("staging-only"));
      assertTrue(prod.flag("staging-only").isEmpty());
    }

    try (FlagpoleClient staging =
        client(FakeTransport.json(SAMPLE), config().environments(List.of("staging")))) {
      staging.start();
      assertTrue(staging.isEnabled("staging-only"));
      assertTrue(staging.isEnabled("new-checkout"));
    }
  }

  @Test
  void startThrowsOnApiErrorButClientStaysUsable() {
    try (FlagpoleClient c = client(FakeTransport.json(401, "nope"), config())) {
      FlagpoleException.Api error =
          assertThrows(FlagpoleException.Api.class, c::start);
      assertEquals(401, error.statusCode());
      assertFalse(c.isEnabled("new-checkout"));
    }
  }

  @Test
  void refreshPicksUpChanges() {
    FakeTransport transport = FakeTransport.json(SAMPLE);
    try (FlagpoleClient c = client(transport, config())) {
      c.start();
      assertTrue(c.isEnabled("new-checkout"));

      transport.respondWith(
          url ->
              new FlagTransport.Response(
                  200,
                  "[{ \"_id\": \"1\", \"name\": \"new-checkout\", \"isEnabled\": false, \"environments\": [] }]"));
      c.refresh();
      assertFalse(c.isEnabled("new-checkout"));
    }
  }

  @Test
  void sendsApiKeyHeaderAndEnvironmentsQuery() {
    FakeTransport transport = FakeTransport.json("[]");
    try (FlagpoleClient c =
        client(transport, config().environments(List.of("production", "staging")))) {
      c.start();

      assertEquals("test-key", transport.sentHeaders.get(0).get("x-api-key"));
      String url = transport.requestedUrls.get(0);
      assertTrue(url.startsWith("https://example.test/api/feature-flags/sdk"));
      assertTrue(url.contains("environments=production%2Cstaging"));
    }
  }
}
