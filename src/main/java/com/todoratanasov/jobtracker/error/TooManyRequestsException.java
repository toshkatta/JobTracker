package com.todoratanasov.jobtracker.error;

import java.time.Duration;

public class TooManyRequestsException extends RuntimeException {

  public static final String DETAIL = "Too many attempts. "
      + "Wait the number of seconds in the Retry-After header, then try again.";

  private final transient Duration retryAfter;

  public TooManyRequestsException(Duration retryAfter) {
    super(DETAIL);
    this.retryAfter = retryAfter;
  }

  public Duration getRetryAfter() {
    return retryAfter;
  }
}
