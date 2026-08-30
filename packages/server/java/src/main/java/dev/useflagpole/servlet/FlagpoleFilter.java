package dev.useflagpole.servlet;

import dev.useflagpole.FlagpoleClient;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.io.IOException;
import java.util.Optional;

/**
 * Puts the {@link FlagpoleClient} on the request as an attribute so downstream code can read flags:
 *
 * <pre>{@code
 * FlagpoleClient flagpole = FlagpoleFilter.fromRequest(request).orElseThrow();
 * if (flagpole.isEnabled("new-checkout")) { ... }
 * }</pre>
 */
public final class FlagpoleFilter implements Filter {

  /** Request attribute key the client is stored under. */
  public static final String ATTRIBUTE = "flagpole";

  private final FlagpoleClient client;

  public FlagpoleFilter(FlagpoleClient client) {
    this.client = client;
  }

  /** The client attached by a {@link FlagpoleFilter} earlier in the chain, if any. */
  public static Optional<FlagpoleClient> fromRequest(ServletRequest request) {
    Object value = request.getAttribute(ATTRIBUTE);
    return value instanceof FlagpoleClient c ? Optional.of(c) : Optional.empty();
  }

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    request.setAttribute(ATTRIBUTE, client);
    chain.doFilter(request, response);
  }
}
