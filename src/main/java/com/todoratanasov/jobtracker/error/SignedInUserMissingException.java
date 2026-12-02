package com.todoratanasov.jobtracker.error;

import java.util.UUID;

public class SignedInUserMissingException extends RuntimeException {

  public SignedInUserMissingException(UUID id) {
    super("User " + id + " no longer exists");
  }
}
