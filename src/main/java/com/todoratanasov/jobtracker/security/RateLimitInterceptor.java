package com.todoratanasov.jobtracker.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/** Counts each request before its body is read, so a malformed body still uses up the limit. */
public class RateLimitInterceptor implements HandlerInterceptor {

  private final AddressRateLimiter limiter;

  public RateLimitInterceptor(AddressRateLimiter limiter) {
    this.limiter = limiter;
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    limiter.consume(request.getRemoteAddr());
    return true;
  }
}
