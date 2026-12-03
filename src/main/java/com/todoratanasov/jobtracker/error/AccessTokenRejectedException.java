package com.todoratanasov.jobtracker.error;

import org.springframework.security.core.AuthenticationException;

/**
 * Spring Security rejected the request's access token (missing, malformed, invalid or expired). Raised only by
 * ProblemAuthenticationEntryPoint, so the problem body never depends on which Spring exception caused it.
 */
public class AccessTokenRejectedException extends RuntimeException {

  public AccessTokenRejectedException(AuthenticationException cause) {
    super("Missing, invalid or expired access token", cause);
  }
}
