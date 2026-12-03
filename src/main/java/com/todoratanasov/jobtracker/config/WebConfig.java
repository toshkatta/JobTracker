package com.todoratanasov.jobtracker.config;

import com.todoratanasov.jobtracker.JobtrackerApplication;
import com.todoratanasov.jobtracker.controller.ApiPaths;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.yaml.JacksonYamlHttpMessageConverter;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  @Override
  public void configurePathMatch(PathMatchConfigurer configurer) {
    configurer
        .addPathPrefix(ApiPaths.API_PREFIX, HandlerTypePredicate.forBasePackageClass(JobtrackerApplication.class));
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
