package dev.useflagpole.spring;

import dev.useflagpole.FlagpoleEnvironment;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Binds {@code flagpole.*} application properties. */
@ConfigurationProperties("flagpole")
public class FlagpoleProperties {

  /** API key from the Flagpole dashboard. Required to activate the auto-configuration. */
  private String apiKey;

  /** Which backend to talk to. */
  private FlagpoleEnvironment environment = FlagpoleEnvironment.PRODUCTION;

  /** Flag environments to load and evaluate against. Empty means "all". */
  private List<String> environments;

  /** How often to re-fetch the flag set. {@code 0} disables polling. */
  private Duration pollInterval = Duration.ofSeconds(30);

  /** Per-request timeout. */
  private Duration requestTimeout = Duration.ofSeconds(10);

  /** Fallback values for flags that fail to load. */
  private Map<String, Boolean> fallbacks = new HashMap<>();

  public String getApiKey() {
    return apiKey;
  }

  public void setApiKey(String apiKey) {
    this.apiKey = apiKey;
  }

  public FlagpoleEnvironment getEnvironment() {
    return environment;
  }

  public void setEnvironment(FlagpoleEnvironment environment) {
    this.environment = environment;
  }

  public List<String> getEnvironments() {
    return environments;
  }

  public void setEnvironments(List<String> environments) {
    this.environments = environments;
  }

  public Duration getPollInterval() {
    return pollInterval;
  }

  public void setPollInterval(Duration pollInterval) {
    this.pollInterval = pollInterval;
  }

  public Duration getRequestTimeout() {
    return requestTimeout;
  }

  public void setRequestTimeout(Duration requestTimeout) {
    this.requestTimeout = requestTimeout;
  }

  public Map<String, Boolean> getFallbacks() {
    return fallbacks;
  }

  public void setFallbacks(Map<String, Boolean> fallbacks) {
    this.fallbacks = fallbacks;
  }
}
