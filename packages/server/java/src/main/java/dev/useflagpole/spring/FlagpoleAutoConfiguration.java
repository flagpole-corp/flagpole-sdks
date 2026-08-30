package dev.useflagpole.spring;

import dev.useflagpole.FlagpoleClient;
import dev.useflagpole.FlagpoleConfig;
import dev.useflagpole.FlagpoleException;
import dev.useflagpole.servlet.FlagpoleFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires a {@link FlagpoleClient} from {@code flagpole.*} properties, registers a {@link
 * FlagpoleFilter}, and enforces {@link RequireFeatureFlag}. Active as soon as {@code flagpole.api-key}
 * is set.
 */
@AutoConfiguration
@ConditionalOnClass(DispatcherServlet.class)
@ConditionalOnProperty(prefix = "flagpole", name = "api-key")
@EnableConfigurationProperties(FlagpoleProperties.class)
public class FlagpoleAutoConfiguration {

  private static final System.Logger LOG = System.getLogger("dev.useflagpole");

  @Bean(destroyMethod = "close")
  @ConditionalOnMissingBean
  public FlagpoleClient flagpoleClient(FlagpoleProperties props) {
    FlagpoleConfig config =
        FlagpoleConfig.builder()
            .environment(props.getEnvironment())
            .environments(props.getEnvironments())
            .pollInterval(props.getPollInterval())
            .requestTimeout(props.getRequestTimeout())
            .fallbacks(props.getFallbacks())
            .build();

    FlagpoleClient client = new FlagpoleClient(props.getApiKey(), config);
    try {
      client.start();
    } catch (FlagpoleException e) {
      // Fail-safe: let the app boot; polling keeps retrying and reads use fallbacks.
      LOG.log(System.Logger.Level.WARNING, "Flagpole initial fetch failed: " + e.getMessage());
    }
    return client;
  }

  @Bean
  @ConditionalOnMissingBean
  public FilterRegistrationBean<FlagpoleFilter> flagpoleFilterRegistration(FlagpoleClient client) {
    FilterRegistrationBean<FlagpoleFilter> registration =
        new FilterRegistrationBean<>(new FlagpoleFilter(client));
    registration.addUrlPatterns("/*");
    return registration;
  }

  @Bean
  public WebMvcConfigurer flagpoleWebMvcConfigurer(FlagpoleClient client) {
    return new WebMvcConfigurer() {
      @Override
      public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new FeatureFlagInterceptor(client));
      }
    };
  }
}
