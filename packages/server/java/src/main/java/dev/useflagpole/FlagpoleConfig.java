package dev.useflagpole;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Options for a {@link FlagpoleClient}. Immutable; build with {@link #builder()}.
 *
 * <pre>{@code
 * FlagpoleConfig config = FlagpoleConfig.builder()
 *     .environments(List.of("production"))
 *     .pollInterval(Duration.ofSeconds(15))
 *     .fallback("new-checkout", false)
 *     .build();
 * }</pre>
 */
public final class FlagpoleConfig {

  private final FlagpoleEnvironment environment;
  private final List<String> environments;
  private final Duration pollInterval;
  private final Duration requestTimeout;
  private final Map<String, Boolean> fallbacks;
  private final String baseUrlOverride;

  private FlagpoleConfig(Builder b) {
    this.environment = b.environment;
    this.environments = b.environments == null ? null : List.copyOf(b.environments);
    this.pollInterval = b.pollInterval;
    this.requestTimeout = b.requestTimeout;
    this.fallbacks = Map.copyOf(b.fallbacks);
    this.baseUrlOverride = b.baseUrlOverride;
  }

  public static FlagpoleConfig defaults() {
    return builder().build();
  }

  public static Builder builder() {
    return new Builder();
  }

  /** Which Flagpole backend to talk to. */
  public FlagpoleEnvironment environment() {
    return environment;
  }

  /** Flag environments to load and evaluate against; {@code null} means "all". */
  public List<String> environments() {
    return environments;
  }

  /**
   * How often to re-fetch the flag set. Default 30s. {@link Duration#ZERO} disables polling. The Java
   * SDK <strong>polls</strong>; it does not hold a WebSocket.
   */
  public Duration pollInterval() {
    return pollInterval;
  }

  public Duration requestTimeout() {
    return requestTimeout;
  }

  /** Value returned by {@link FlagpoleClient#isEnabled} for a flag that isn't loaded. */
  public Map<String, Boolean> fallbacks() {
    return fallbacks;
  }

  /** Overrides the REST base URL derived from {@link #environment()}. */
  public String baseUrlOverride() {
    return baseUrlOverride;
  }

  String resolvedBaseUrl() {
    return baseUrlOverride != null ? baseUrlOverride : environment.apiBaseUrl();
  }

  public static final class Builder {
    private FlagpoleEnvironment environment = FlagpoleEnvironment.PRODUCTION;
    private List<String> environments;
    private Duration pollInterval = Duration.ofSeconds(30);
    private Duration requestTimeout = Duration.ofSeconds(10);
    private Map<String, Boolean> fallbacks = new HashMap<>();
    private String baseUrlOverride;

    private Builder() {}

    public Builder environment(FlagpoleEnvironment environment) {
      this.environment = environment;
      return this;
    }

    public Builder environments(List<String> environments) {
      this.environments = environments;
      return this;
    }

    public Builder pollInterval(Duration pollInterval) {
      this.pollInterval = pollInterval;
      return this;
    }

    public Builder requestTimeout(Duration requestTimeout) {
      this.requestTimeout = requestTimeout;
      return this;
    }

    public Builder fallbacks(Map<String, Boolean> fallbacks) {
      this.fallbacks = new HashMap<>(fallbacks);
      return this;
    }

    public Builder fallback(String flagName, boolean value) {
      this.fallbacks.put(flagName, value);
      return this;
    }

    public Builder baseUrlOverride(String baseUrlOverride) {
      this.baseUrlOverride = baseUrlOverride;
      return this;
    }

    public FlagpoleConfig build() {
      return new FlagpoleConfig(this);
    }
  }
}
