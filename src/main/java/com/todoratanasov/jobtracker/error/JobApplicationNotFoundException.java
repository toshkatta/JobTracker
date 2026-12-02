package com.todoratanasov.jobtracker.error;

import java.util.UUID;

public class JobApplicationNotFoundException extends RuntimeException {

  public JobApplicationNotFoundException(UUID id) {
    super("Job application " + id + " not found");
  }
}
