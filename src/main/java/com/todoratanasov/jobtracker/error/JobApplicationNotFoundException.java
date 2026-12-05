package com.todoratanasov.jobtracker.error;

import java.util.UUID;

public class JobApplicationNotFoundException extends RuntimeException {

  public static final String TITLE = "Job application not found";

  public JobApplicationNotFoundException(UUID id) {
    super("Job application " + id + " not found");
  }
}
