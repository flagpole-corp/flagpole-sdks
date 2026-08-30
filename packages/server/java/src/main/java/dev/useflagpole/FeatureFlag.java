package dev.useflagpole;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * A single feature flag as returned by the Flagpole API.
 *
 * <p>{@code createdAt} / {@code updatedAt} are the raw ISO-8601 strings from the API; parse with
 * {@link java.time.Instant#parse} if you need a timestamp.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FeatureFlag(
    @JsonProperty("_id") String id,
    String name,
    String description,
    boolean isEnabled,
    String project,
    String organization,
    Map<String, Object> conditions,
    List<String> environments,
    String createdAt,
    String updatedAt) {

  public FeatureFlag {
    id = id == null ? "" : id;
    name = name == null ? "" : name;
    description = description == null ? "" : description;
    project = project == null ? "" : project;
    organization = organization == null ? "" : organization;
    conditions = conditions == null ? Map.of() : conditions;
    environments = environments == null ? List.of() : environments;
  }
}
