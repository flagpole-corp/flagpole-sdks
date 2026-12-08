package dev.useflagpole.internal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.useflagpole.FeatureFlag;
import dev.useflagpole.FlagpoleException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Minimal REST client for the Flagpole SDK endpoint. */
public final class ApiClient {

  /** Response header naming the API key's environment (spec/evaluation.md). */
  public static final String ENVIRONMENT_HEADER = "X-Flagpole-Environment";

  /**
   * The flags of one fetch, plus the API key's environment when the key is scoped to one ({@code
   * null} for a legacy project-wide key or an API without the header).
   */
  public record FlagSet(List<FeatureFlag> flags, String environment) {}

  private static final TypeReference<List<FeatureFlag>> FLAG_LIST =
      new TypeReference<List<FeatureFlag>>() {};

  private final String apiKey;
  private final String endpoint;
  private final FlagTransport transport;
  private final ObjectMapper mapper =
      new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

  public ApiClient(String apiKey, String baseUrl, FlagTransport transport) {
    this.apiKey = apiKey;
    this.endpoint = stripTrailingSlash(baseUrl) + "/api/feature-flags/sdk";
    this.transport = transport;
  }

  /** {@code GET /api/feature-flags/sdk}, optionally filtered server-side by {@code environments}. */
  public FlagSet fetchFlags(List<String> environments) {
    String url = endpoint;
    if (environments != null && !environments.isEmpty()) {
      url += "?environments=" + URLEncoder.encode(String.join(",", environments), StandardCharsets.UTF_8);
    }

    FlagTransport.Response response =
        transport.get(url, Map.of("x-api-key", apiKey, "Accept", "application/json"));

    int status = response.statusCode();
    if (status < 200 || status >= 300) {
      throw new FlagpoleException.Api(status, response.body());
    }

    try {
      List<FeatureFlag> flags = mapper.readValue(response.body(), FLAG_LIST);
      return new FlagSet(
          flags == null ? List.of() : flags,
          scopedEnvironment(response.header(ENVIRONMENT_HEADER)));
    } catch (Exception e) {
      throw new FlagpoleException.InvalidResponse("could not decode flag list: " + e.getMessage(), e);
    }
  }

  /** An environment key, or {@code null} for {@code *}, blank or a missing header. */
  static String scopedEnvironment(String header) {
    if (header == null) {
      return null;
    }
    String value = header.trim();
    return value.isEmpty() || value.equals("*") ? null : value;
  }

  private static String stripTrailingSlash(String s) {
    return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
  }
}
