package dev.useflagpole;

import dev.useflagpole.internal.ApiClient;
import dev.useflagpole.internal.HttpClientTransport;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Loads feature flags from Flagpole, keeps them fresh by polling, and evaluates them with environment
 * targeting.
 *
 * <p>{@link #isEnabled(String)} is a lock-free in-memory read, safe on hot paths. Create one client
 * per process, share it, and {@link #close()} it on shutdown (it is {@link AutoCloseable}).
 *
 * <pre>{@code
 * FlagpoleClient client = new FlagpoleClient("fp_live_...");
 * client.start();
 * if (client.isEnabled("new-checkout")) { ... }
 * }</pre>
 *
 * <h2>Updates are by polling, not streaming</h2>
 *
 * <p>Unlike the React / React Native / Flutter SDKs, this client does not hold a WebSocket. {@link
 * #start()} fetches once, then re-fetches every {@link FlagpoleConfig#pollInterval()} (default 30s). A
 * flag change takes up to one interval to reach the app; lower the interval or call {@link
 * #refresh()} after a known change.
 */
public final class FlagpoleClient implements AutoCloseable {

  private static final System.Logger LOG = System.getLogger("dev.useflagpole");

  private final FlagpoleConfig config;
  private final ApiClient api;
  private final List<String> environmentFilter;

  private volatile Map<String, FeatureFlag> flags = Map.of();
  private volatile String serverEnvironment;
  private volatile boolean started = false;
  private ScheduledExecutorService scheduler;

  public FlagpoleClient(String apiKey) {
    this(apiKey, FlagpoleConfig.defaults());
  }

  public FlagpoleClient(String apiKey, FlagpoleConfig config) {
    this.config = config;
    this.environmentFilter = config.environments();
    this.api =
        new ApiClient(
            apiKey, config.resolvedBaseUrl(), new HttpClientTransport(config.requestTimeout()));
  }

  /**
   * Fetches the initial flag set, then starts polling.
   *
   * <p>Throws if the first fetch fails — the client stays usable and keeps polling, and {@link
   * #isEnabled} returns fallbacks until a later fetch succeeds. Calling {@code start()} again just
   * triggers a {@link #refresh()}.
   */
  public synchronized void start() {
    if (scheduler != null) {
      refresh();
      return;
    }
    try {
      refresh();
    } finally {
      started = true;
      long millis = config.pollInterval().toMillis();
      if (millis > 0) {
        scheduler = Executors.newSingleThreadScheduledExecutor(FlagpoleClient::daemonThread);
        scheduler.scheduleWithFixedDelay(this::poll, millis, millis, TimeUnit.MILLISECONDS);
      }
    }
  }

  /** Re-fetches every flag now. Throws {@link FlagpoleException} on failure. */
  public void refresh() {
    ApiClient.FlagSet loaded = api.fetchFlags(environmentFilter);
    this.serverEnvironment = loaded.environment();
    this.flags =
        loaded.flags().stream()
            .filter(this::matchesEnvironment)
            .collect(Collectors.toUnmodifiableMap(FeatureFlag::name, f -> f, (a, b) -> b));
  }

  /**
   * Whether {@code name} is on for this client's environments.
   *
   * <p>Returns the configured fallback (default {@code false}) for an unknown flag, a disabled flag,
   * or a flag whose environments do not intersect {@link FlagpoleConfig#environments()}. Never throws.
   */
  public boolean isEnabled(String name) {
    FeatureFlag flag = flags.get(name);
    if (flag == null) {
      return config.fallbacks().getOrDefault(name, false);
    }
    return flag.isEnabled() && matchesEnvironment(flag);
  }

  /** The full {@link FeatureFlag} for {@code name}, or empty if it is not loaded. */
  public Optional<FeatureFlag> flag(String name) {
    return Optional.ofNullable(flags.get(name));
  }

  /** A snapshot of every loaded flag. */
  public Map<String, FeatureFlag> allFlags() {
    return flags;
  }

  /**
   * The environments this client evaluates for: the API key's environment when the server reports
   * one ({@code X-Flagpole-Environment}), otherwise {@link FlagpoleConfig#environments()}.
   */
  public List<String> environments() {
    String scoped = serverEnvironment;
    return scoped != null ? List.of(scoped) : environmentFilter;
  }

  public boolean isStarted() {
    return started;
  }

  /** Stops polling. Loaded flags stay readable. Safe to call more than once. */
  @Override
  public synchronized void close() {
    if (scheduler != null) {
      scheduler.shutdownNow();
      scheduler = null;
    }
    started = false;
  }

  private void poll() {
    try {
      refresh();
    } catch (RuntimeException e) {
      LOG.log(System.Logger.Level.WARNING, "Flagpole poll failed: " + e.getMessage());
    }
  }

  private boolean matchesEnvironment(FeatureFlag flag) {
    if (flag.environments().isEmpty()) {
      return true;
    }
    List<String> filter = environments();
    if (filter == null || filter.isEmpty()) {
      return true;
    }
    return flag.environments().stream().anyMatch(filter::contains);
  }

  private static Thread daemonThread(Runnable r) {
    Thread t = new Thread(r, "flagpole-poller");
    t.setDaemon(true);
    return t;
  }
}
