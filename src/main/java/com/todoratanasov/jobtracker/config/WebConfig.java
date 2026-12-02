package com.todoratanasov.jobtracker.config;

import com.todoratanasov.jobtracker.JobtrackerApplication;
import com.todoratanasov.jobtracker.controller.ApiPaths;
import org.springframework.context.annotation.Configuration;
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
}
