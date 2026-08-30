package dev.useflagpole.spring;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Gate a Spring MVC handler method on a feature flag. When the flag is off, {@link
 * FeatureFlagInterceptor} responds with {@link #disabledStatus()} (default 404) and the handler does
 * not run.
 *
 * <pre>{@code
 * @GetMapping("/beta")
 * @RequireFeatureFlag("beta-access")
 * public BetaResponse beta() { ... }
 * }</pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireFeatureFlag {

  /** The flag key. */
  String value();

  /** Response status when the flag is off. */
  int disabledStatus() default 404;
}
