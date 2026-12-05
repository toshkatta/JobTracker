package com.todoratanasov.jobtracker.error;

public class InvalidCredentialsException extends RuntimeException {

  public static final String DETAIL = "Invalid email or password";

  public InvalidCredentialsException() {
    super(DETAIL);
  }
}
