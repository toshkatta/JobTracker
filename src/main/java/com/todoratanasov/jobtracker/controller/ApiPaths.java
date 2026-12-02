package com.todoratanasov.jobtracker.controller;

public final class ApiPaths {

  public static final String API_PREFIX = "/api";
  public static final String JOB_APPLICATIONS = "/job-applications";
  public static final String JOB_APPLICATION_NOTES = JOB_APPLICATIONS + "/{jobApplicationId}/notes";
  public static final String AUTH = "/auth";
  public static final String REGISTER = "/register";
  public static final String LOGIN = "/login";
  public static final String REFRESH = "/refresh";
  public static final String LOGOUT = "/logout";
  public static final String WEB = "/web";
  public static final String USERS = "/users";
  public static final String ME = "/me";
  public static final String API_DOCS = "/docs";
  public static final String SWAGGER_UI = "/swagger-ui";
  public static final String ACTUATOR_HEALTH = "/actuator/health";

  private ApiPaths() {
  }
}
