package dev.useflagpole;

import java.util.Arrays;
import java.util.List;

/**
 * The Flagpole backend a client talks to.
 *
 * <p>This selects the REST host. It is distinct from the <em>flag</em> environments passed to {@link
 * FlagpoleConfig#environments()}, which filter which flags are loaded.
 */
public enum FlagpoleEnvironment {
  DEVELOPMENT("http://localhost:5000"),
  STAGING("https://api.staging.useflagpole.dev"),
  PRODUCTION("https://useflagpole-api.onrender.com");

  private final String apiBaseUrl;

  FlagpoleEnvironment(String apiBaseUrl) {
    this.apiBaseUrl = apiBaseUrl;
  }

  public String apiBaseUrl() {
    return apiBaseUrl;
  }

  /** The recognised flag environment names ({@code development}, {@code staging}, {@code production}). */
  public static List<String> names() {
    return Arrays.stream(values()).map(e -> e.name().toLowerCase()).toList();
  }
}
