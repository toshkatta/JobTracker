package com.todoratanasov.jobtracker.config;

import com.todoratanasov.jobtracker.JobtrackerApplication;
import com.todoratanasov.jobtracker.controller.ApiPaths;
import com.todoratanasov.jobtracker.security.AddressRateLimiter;
import com.todoratanasov.jobtracker.security.RateLimitInterceptor;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.yaml.JacksonYamlHttpMessageConverter;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  private final RateLimitProperties rateLimitProperties;

  public WebConfig(RateLimitProperties rateLimitProperties) {
    this.rateLimitProperties = rateLimitProperties;
  }

  @Override
  public void configurePathMatch(PathMatchConfigurer configurer) {
    // The error controller answers the servlet container's forward to /error, which never carries the prefix
    configurer.addPathPrefix(
        ApiPaths.API_PREFIX,
        HandlerTypePredicate.forBasePackageClass(JobtrackerApplication.class)
            .and(type -> !ErrorController.class.isAssignableFrom(type))
    );
  }

  // Login and web login check the same password, so they share one limiter and one count per address.
  // Registration has its own, so signing up never uses up anyone's logins.
  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new RateLimitInterceptor(new AddressRateLimiter(rateLimitProperties.login())))
        .addPathPatterns(
            ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.LOGIN,
            ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.WEB + ApiPaths.LOGIN
        );
    registry.addInterceptor(new RateLimitInterceptor(new AddressRateLimiter(rateLimitProperties.register())))
        .addPathPatterns(ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.REGISTER);
  }

  // springdoc brings jackson-dataformat-yaml for /docs.yaml, and Spring registers a YAML converter whenever it is
  // present; the API speaks JSON only, so drop it. /docs.yaml is unaffected: springdoc writes it as a String.
  @Override
  public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
    builder.configureMessageConvertersList(
        converters -> converters.removeIf(converter -> converter instanceof JacksonYamlHttpMessageConverter)
    );
  }
}
