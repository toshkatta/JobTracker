package com.todoratanasov.jobtracker.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

public class InvalidRefreshTokenException extends RuntimeException {

  public InvalidRefreshTokenException() {
    super("Invalid refresh token");
  }

  /** The 401 body, shared by every handler of this exception, including those that add their own headers. */
  public ProblemDetail toProblem() {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, getMessage());
    problem.setTitle("Authentication failed");
    return problem;
  }
}
