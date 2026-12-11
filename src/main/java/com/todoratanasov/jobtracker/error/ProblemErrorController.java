package com.todoratanasov.jobtracker.error;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answers the servlet container's forward to /error with the same problem+json bodies as GlobalExceptionHandler. The
 * container forwards an error that happened outside Spring MVC: an exception thrown in a filter, or a status Spring
 * Security's firewall sends for a malformed URL (a ';', '//' or encoded '..' in the path). Replaces Spring Boot's
 * BasicErrorController, whose {timestamp, status, error, path} JSON the docs don't describe.
 */
@NullMarked
@Hidden
@RestController
@RequestMapping("${server.error.path:/error}")
public class ProblemErrorController implements ErrorController {

  // Any method, since the forward keeps the original request's. Tomcat has already logged a thrown exception at ERROR,
  // so this logs nothing.
  @RequestMapping
  public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
    return ResponseEntity.of(problemFor(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE))).build();
  }

  private static ProblemDetail problemFor(@Nullable Object forwardedStatus) {
    // A request for /error itself carries no status: nothing was forwarded, so there is nothing here
    if (forwardedStatus == null) {
      return GlobalExceptionHandler.rejectedRequestProblem(HttpStatus.NOT_FOUND);
    }
    HttpStatus status = HttpStatus.resolve((Integer) forwardedStatus);
    // A status outside the HTTP spec has no reason phrase to use as the title, and the docs describe none. Untested:
    // nothing in the application sends one
    if (status == null || status == HttpStatus.INTERNAL_SERVER_ERROR) {
      return GlobalExceptionHandler.unexpectedErrorProblem();
    }
    return GlobalExceptionHandler.rejectedRequestProblem(status);
  }
}
