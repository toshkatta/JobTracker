package com.todoratanasov.jobtracker.error;

public class InvalidSortException extends RuntimeException {

  public static final String TITLE = "Invalid sort parameter";

  public InvalidSortException(String property) {
    super("Cannot sort by '" + property + "'");
  }
}
