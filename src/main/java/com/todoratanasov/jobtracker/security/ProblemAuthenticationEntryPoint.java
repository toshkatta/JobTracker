package com.todoratanasov.jobtracker.security;

import com.todoratanasov.jobtracker.error.AccessTokenRejectedException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Answers a missing, malformed, invalid or expired access token with Spring's Bearer challenge plus a problem+json
 * body, so a client sees the same 401 shape as every other authentication failure.
 */
@Component
public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final AuthenticationEntryPoint bearerChallenge = new BearerTokenAuthenticationEntryPoint();
  private final HandlerExceptionResolver exceptionResolver;

  // The security filters run before Spring MVC, so the body is handed to MVC's exception handling, which writes it
  // through GlobalExceptionHandler like every other problem
  public ProblemAuthenticationEntryPoint(
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver
  ) {
    this.exceptionResolver = exceptionResolver;
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException
  ) throws IOException, ServletException {
    bearerChallenge.commence(request, response, authException);
    AccessTokenRejectedException rejected = new AccessTokenRejectedException(authException);
    if (exceptionResolver.resolveException(request, response, null, rejected) == null) {
      // Without a handler the client would get a bare 401 and nothing would notice
      throw new IllegalStateException("No exception handler wrote the access token problem", rejected);
    }
  }
}
