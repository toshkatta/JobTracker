package com.todoratanasov.jobtracker.error;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@NullMarked
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  /** The title of every 401, whatever was rejected; the detail says what. */
  public static final String AUTHENTICATION_FAILED_TITLE = "Authentication failed";
  public static final String VALIDATION_FAILED_TITLE = "Validation failed";
  public static final String VALIDATION_FAILED_DETAIL = "Request validation failed";
  /** Names nothing internal: the exception's own message may carry SQL, hostnames or secrets. */
  public static final String UNEXPECTED_ERROR_DETAIL = "An unexpected error occurred";
  /** Names nothing internal: the servlet's error message can describe the rejected URL or the server's setup. */
  private static final String REJECTED_REQUEST_DETAIL = "The request was rejected";

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  record FieldViolation(String field, String message) {
  }

  @Override
  protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request
  ) {
    List<FieldError> fieldErrors = ex.getBindingResult().getFieldErrors();
    // A parameter that can't be read at all wins over the rest, as it did when each was bound on its own: Spring
    // answered the first conversion failure before validating anything
    var conversionFailure = fieldErrors.stream()
        .filter(error -> error.contains(TypeMismatchException.class))
        .findFirst();
    if (conversionFailure.isPresent()) {
      return handleExceptionInternal(ex, conversionFailed(conversionFailure.get()), headers, status, request);
    }

    List<FieldViolation> errors = fieldErrors
        .stream()
        .map(
            error -> new FieldViolation(
                error.getField(),
                Objects.requireNonNullElse(error.getDefaultMessage(), "Invalid value")
            )
        )
        .toList();

    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, VALIDATION_FAILED_DETAIL);
    problem.setTitle(VALIDATION_FAILED_TITLE);
    problem.setProperty("errors", errors);

    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  // Spring's own 500s (a response it can't write, a misnamed path variable) are bugs too; their detail would name the
  // route's internals, and the docs promise one fixed body for every 500
  @Override
  protected @Nullable ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      @Nullable Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request
  ) {
    Object problem = statusCode.value() == HttpStatus.INTERNAL_SERVER_ERROR.value() ? unexpectedError(ex) : body;
    return super.handleExceptionInternal(ex, problem, headers, statusCode, request);
  }

  @ExceptionHandler(JobApplicationNotFoundException.class)
  public ProblemDetail handleNotFound(JobApplicationNotFoundException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    problem.setTitle(JobApplicationNotFoundException.TITLE);
    return problem;
  }

  @ExceptionHandler(NoteNotFoundException.class)
  public ProblemDetail handleNoteNotFound(NoteNotFoundException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    problem.setTitle(NoteNotFoundException.TITLE);
    return problem;
  }

  @ExceptionHandler(InvalidSortException.class)
  public ProblemDetail handleInvalidSort(InvalidSortException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    problem.setTitle(InvalidSortException.TITLE);
    return problem;
  }

  @ExceptionHandler(EmailAlreadyUsedException.class)
  public ProblemDetail handleEmailAlreadyUsed(EmailAlreadyUsedException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    problem.setTitle(EmailAlreadyUsedException.TITLE);
    return problem;
  }

  @ExceptionHandler(InvalidCredentialsException.class)
  public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
    return authenticationFailed(ex.getMessage());
  }

  // The detail is the exception's fixed message, not Spring's, which can include JWT parser internals; the
  // WWW-Authenticate header still carries the specifics
  @ExceptionHandler(AccessTokenRejectedException.class)
  public ProblemDetail handleAccessTokenRejected(AccessTokenRejectedException ex) {
    return authenticationFailed(ex.getMessage());
  }

  @ExceptionHandler(SignedInUserMissingException.class)
  public ProblemDetail handleSignedInUserMissing(SignedInUserMissingException ex) {
    // 401, not 404, so the client treats it as a dead session and goes back to the login screen
    return authenticationFailed(ex.getMessage());
  }

  @ExceptionHandler(InvalidRefreshTokenException.class)
  public ProblemDetail handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
    return ex.toProblem();
  }

  @ExceptionHandler(TooManyRequestsException.class)
  public ResponseEntity<ProblemDetail> handleTooManyRequests(TooManyRequestsException ex) {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .header(HttpHeaders.RETRY_AFTER, String.valueOf(wholeSecondsRoundedUp(ex.getRetryAfter())))
        .body(reasonPhraseProblem(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage()));
  }

  // Spring's own exceptions keep their handlers from ResponseEntityExceptionHandler, which match them more closely.
  // Without this one, an exception would escape to the servlet container's /error forward.
  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception ex) {
    return unexpectedError(ex);
  }

  /** The one body of every 500, whether it came through this handler or the container's forward to /error. */
  public static ProblemDetail unexpectedErrorProblem() {
    return reasonPhraseProblem(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_DETAIL);
  }

  /**
   * The body of any other status the container forwards to /error, such as the firewall's 400 for a malformed URL. The
   * error happened outside Spring MVC, so there is no exception to hand to a handler here.
   */
  public static ProblemDetail rejectedRequestProblem(HttpStatus status) {
    return reasonPhraseProblem(status, REJECTED_REQUEST_DETAIL);
  }

  private static ProblemDetail unexpectedError(Exception ex) {
    log.error("Unexpected error", ex);
    return unexpectedErrorProblem();
  }

  /**
   * A query parameter bound into a record that can't be converted (an unknown status) is answered like one bound on its
   * own, which Spring answers itself: the parameter and the value as sent, and none of the Java types its own message
   * names. Repeated values are joined with commas, the way a client could have sent them in one.
   */
  private static ProblemDetail conversionFailed(FieldError error) {
    Object rejected = error.getRejectedValue();
    String value = (rejected instanceof String[] values) ? String.join(",", values) : String.valueOf(rejected);
    return reasonPhraseProblem(
        HttpStatus.BAD_REQUEST,
        "Failed to convert '" + error.getField() + "' with value: '" + value + "'"
    );
  }

  // Titled like Spring's own problems, by the status's reason phrase
  private static ProblemDetail reasonPhraseProblem(HttpStatus status, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(status.getReasonPhrase());
    return problem;
  }

  // Retry-After counts whole seconds; rounding down would invite a retry that is refused again
  private static long wholeSecondsRoundedUp(Duration wait) {
    return Math.max(1, wait.plusNanos(999_999_999).toSeconds());
  }

  private static ProblemDetail authenticationFailed(String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detail);
    problem.setTitle(AUTHENTICATION_FAILED_TITLE);
    return problem;
  }
}
