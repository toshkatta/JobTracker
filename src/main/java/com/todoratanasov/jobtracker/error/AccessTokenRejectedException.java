package com.todoratanasov.jobtracker.error;

import org.springframework.security.core.AuthenticationException;

/**
 * Spring Security rejected the request's access token (missing, malformed, invalid or expired). Raised only by
 * ProblemAuthenticationEntryPoint, so the problem body never depends on which Spring exception caused it.
 */
public class AccessTokenRejectedException extends RuntimeException {

  public static final String DETAIL = "Missing, invalid or expired access token";

  public AccessTokenRejectedException(AuthenticationException cause) {
    super(DETAIL, cause);
  }
}
