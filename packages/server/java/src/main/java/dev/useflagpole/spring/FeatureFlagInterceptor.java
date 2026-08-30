package dev.useflagpole.spring;

import dev.useflagpole.FlagpoleClient;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Enforces {@link RequireFeatureFlag} on Spring MVC handler methods. Registered automatically by
 * {@link FlagpoleAutoConfiguration}.
 */
public class FeatureFlagInterceptor implements HandlerInterceptor {

  private final FlagpoleClient client;

  public FeatureFlagInterceptor(FlagpoleClient client) {
    this.client = client;
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
      throws Exception {
    if (!(handler instanceof HandlerMethod handlerMethod)) {
      return true;
    }

    RequireFeatureFlag annotation = handlerMethod.getMethodAnnotation(RequireFeatureFlag.class);
    if (annotation == null) {
      annotation = handlerMethod.getBeanType().getAnnotation(RequireFeatureFlag.class);
    }
    if (annotation == null) {
      return true;
    }

    if (client.isEnabled(annotation.value())) {
      return true;
    }
    response.sendError(annotation.disabledStatus());
    return false;
  }
}
