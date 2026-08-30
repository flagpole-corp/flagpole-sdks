package dev.useflagpole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FeatureFlagTest {

  private final ObjectMapper mapper =
      new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

  @Test
  void decodesFullPayload() throws Exception {
    String body =
        """
        {
          "_id": "abc123",
          "name": "promo-2026",
          "description": "spring promo",
          "isEnabled": true,
          "project": "web",
          "organization": "acme",
          "environments": ["production", "staging"],
          "conditions": { "rollout": { "percentage": 25 } },
          "createdAt": "2026-03-01T12:00:00Z",
          "__v": 3
        }
        """;
    FeatureFlag flag = mapper.readValue(body, FeatureFlag.class);

    assertEquals("abc123", flag.id());
    assertEquals("promo-2026", flag.name());
    assertTrue(flag.isEnabled());
    assertEquals(List.of("production", "staging"), flag.environments());
    assertEquals("2026-03-01T12:00:00Z", flag.createdAt());

    @SuppressWarnings("unchecked")
    Map<String, Object> rollout = (Map<String, Object>) flag.conditions().get("rollout");
    assertEquals(25, ((Number) rollout.get("percentage")).intValue());
  }

  @Test
  void toleratesMissingFields() throws Exception {
    FeatureFlag flag = mapper.readValue("{ \"name\": \"minimal\" }", FeatureFlag.class);

    assertEquals("minimal", flag.name());
    assertEquals("", flag.id());
    assertFalse(flag.isEnabled());
    assertTrue(flag.environments().isEmpty());
    assertTrue(flag.conditions().isEmpty());
  }

  @Test
  void decodesArray() throws Exception {
    String body =
        "[{ \"_id\": \"1\", \"name\": \"a\", \"isEnabled\": true }, { \"_id\": \"2\", \"name\": \"b\" }]";
    List<FeatureFlag> flags = mapper.readValue(body, new TypeReference<List<FeatureFlag>>() {});
    assertEquals(List.of("a", "b"), flags.stream().map(FeatureFlag::name).toList());
  }
}
