package com.todoratanasov.jobtracker.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.rate-limit")
@Validated
public record RateLimitProperties(@NotNull @Valid Limit login, @NotNull @Valid Limit register) {

  /** Up to {@code requests} per {@code period} from one client address, refilled evenly over the period. */
  public record Limit(@Positive int requests, @NotNull @DurationMin(nanos = 1) Duration period) {
  }
}
