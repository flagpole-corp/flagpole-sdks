package dev.useflagpole.servlet;

import dev.useflagpole.FlagpoleClient;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Short-circuits the request with a status code (default 404) unless a flag is on. Map it to the
 * paths you want to gate.
 */
public final class RequireFlagFilter implements Filter {

  private final FlagpoleClient client;
  private final String flagName;
  private final int disabledStatus;

  public RequireFlagFilter(FlagpoleClient client, String flagName) {
    this(client, flagName, HttpServletResponse.SC_NOT_FOUND);
  }

  public RequireFlagFilter(FlagpoleClient client, String flagName, int disabledStatus) {
    this.client = client;
    this.flagName = flagName;
    this.disabledStatus = disabledStatus;
  }

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    if (client.isEnabled(flagName)) {
      chain.doFilter(request, response);
    } else if (response instanceof HttpServletResponse http) {
      http.sendError(disabledStatus);
    } else {
      response.getWriter().close();
    }
  }
}
