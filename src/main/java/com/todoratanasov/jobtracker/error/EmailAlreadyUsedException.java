package com.todoratanasov.jobtracker.error;

public class EmailAlreadyUsedException extends RuntimeException {

  public static final String TITLE = "Email already registered";

  public EmailAlreadyUsedException(String email) {
    super("Email " + email + " is already registered");
  }
}
