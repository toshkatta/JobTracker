package com.todoratanasov.jobtracker.model;

public final class ApiExamples {

  public static final String EMAIL = "user@example.com";
  public static final String PASSWORD = "correct-horse-battery";
  public static final String USER_ID = "0190a1b2-c3d4-7e5f-8a6b-7c8d9e0f1a2d";
  public static final String JOB_APPLICATION_ID = "0190a1b2-c3d4-7e5f-8a6b-7c8d9e0f1a2b";
  public static final String NOTE_ID = "0190a1b2-c3d4-7e5f-8a6b-7c8d9e0f1a2c";
  public static final String TIMESTAMP = "2026-01-01T12:00:00Z";
  /** The wait after the 10th login in a minute, the default limit: one request refills every 6 seconds. */
  public static final int RETRY_AFTER_SECONDS = 6;

  private ApiExamples() {
  }
}
