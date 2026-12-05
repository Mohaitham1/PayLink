package com.paylink.shared.security.config;

import com.paylink.shared.security.filter.JwtAuthenticationInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Web MVC configuration that registers the security interceptor. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

  private final JwtAuthenticationInterceptor jwtInterceptor;

  public WebConfig(JwtAuthenticationInterceptor jwtInterceptor) {
    this.jwtInterceptor = jwtInterceptor;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(jwtInterceptor);
  }
}
