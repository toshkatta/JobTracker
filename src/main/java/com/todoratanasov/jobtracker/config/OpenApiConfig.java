package com.todoratanasov.jobtracker.config;

import com.todoratanasov.jobtracker.controller.WebAuthController;
import com.todoratanasov.jobtracker.error.AccessTokenRejectedException;
import com.todoratanasov.jobtracker.error.EmailAlreadyUsedException;
import com.todoratanasov.jobtracker.error.GlobalExceptionHandler;
import com.todoratanasov.jobtracker.error.InvalidCredentialsException;
import com.todoratanasov.jobtracker.error.InvalidRefreshTokenException;
import com.todoratanasov.jobtracker.error.InvalidSortException;
import com.todoratanasov.jobtracker.error.JobApplicationNotFoundException;
import com.todoratanasov.jobtracker.error.NoteNotFoundException;
import com.todoratanasov.jobtracker.error.TooManyRequestsException;
import com.todoratanasov.jobtracker.model.ApiExamples;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "JobTracker API",
        version = "1.0",
        description = "Track job applications and interview notes. Log in via /api/auth/login, then use "
            + "the Authorize button with the access token."
    ),
    tags = {
      @Tag(name = OpenApiConfig.TAG_AUTH, description = "Public endpoints for accounts and tokens"),
      @Tag(name = OpenApiConfig.TAG_USERS, description = "The user you are signed in as. Needs a Bearer token."),
      @Tag(
          name = OpenApiConfig.TAG_JOB_APPLICATIONS,
          description = "Your own job applications. Every route needs a Bearer token."
      ),
      @Tag(name = OpenApiConfig.TAG_NOTES, description = "Notes attached to one of your job applications.")
    }
)
@SecurityScheme(
    name = OpenApiConfig.BEARER_AUTH,
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT"
)
public class OpenApiConfig {

  public static final String BEARER_AUTH = "bearerAuth";

  public static final String TAG_AUTH = "Authentication";
  public static final String TAG_USERS = "Users";
  public static final String TAG_JOB_APPLICATIONS = "Job applications";
  public static final String TAG_NOTES = "Notes";

  // Names of the shared responses, as references the controllers can use in @ApiResponse(ref = ...)
  public static final String BAD_REQUEST = "#/components/responses/BadRequest";
  public static final String UNAUTHORIZED = "#/components/responses/Unauthorized";
  public static final String JOB_APPLICATION_NOT_FOUND = "#/components/responses/JobApplicationNotFound";
  public static final String NOTE_NOT_FOUND = "#/components/responses/NoteNotFound";
  public static final String EMAIL_CONFLICT = "#/components/responses/EmailConflict";
  public static final String INVALID_CREDENTIALS = "#/components/responses/InvalidCredentials";
  public static final String INVALID_REFRESH_TOKEN = "#/components/responses/InvalidRefreshToken";
  public static final String INVALID_REFRESH_COOKIE = "#/components/responses/InvalidRefreshCookie";
  public static final String TOO_MANY_REQUESTS = "#/components/responses/TooManyRequests";
  private static final String UNSUPPORTED_MEDIA_TYPE = "#/components/responses/UnsupportedMediaType";
  private static final String NOT_ACCEPTABLE = "#/components/responses/NotAcceptable";
  private static final String INTERNAL_SERVER_ERROR = "#/components/responses/InternalServerError";

  private static final String SCHEMAS_PREFIX = "#/components/schemas/";
  private static final String PROBLEM_SCHEMA_REF = SCHEMAS_PREFIX + "Problem";
  private static final String FIELD_ERROR_SCHEMA_REF = SCHEMAS_PREFIX + "ProblemFieldError";

  private static final List<String> TAG_ORDER = List.of(TAG_AUTH, TAG_USERS, TAG_JOB_APPLICATIONS, TAG_NOTES);

  @Bean
  public OpenApiCustomizer sharedErrorResponses() {
    return openApi -> {
      Components components = openApi.getComponents() == null
          ? new Components()
          : openApi.getComponents();
      openApi.setComponents(components);

      components.addSchemas(
          "ProblemFieldError",
          new ObjectSchema()
              .addProperty("field", new StringSchema().example("company"))
              .addProperty("message", new StringSchema().example("must not be blank"))
              .required(List.of("field", "message"))
      );

      // The fields every error shares; each response's own schema adds its exact title, status and detail
      components.addSchemas(
          "Problem",
          new ObjectSchema()
              .description("Error body following RFC 9457 (application/problem+json)")
              .addProperty("title", new StringSchema().description("A short summary of the kind of error"))
              .addProperty("status", new IntegerSchema().description("The HTTP status code"))
              .addProperty("detail", new StringSchema().description("What went wrong with this request"))
              .addProperty(
                  "errors",
                  new ArraySchema()
                      .items(new Schema<Object>().$ref(FIELD_ERROR_SCHEMA_REF))
                      .description("Only present on validation failures: one entry per invalid field")
              )
              .required(List.of("title", "status", "detail"))
      );

      addProblem(
          components,
          "BadRequest",
          "Invalid request. Body validation failures list each invalid field in `errors`; malformed JSON, "
              + "a malformed URL (such as a `;` or `//` in the path), an invalid id, an unknown sort field and a "
              + "query parameter that can't be read (such as an unknown status) return a problem without `errors`. "
              + "For an invalid id, sort field or query parameter, the detail names the rejected value.",
          HttpStatus.BAD_REQUEST,
          List.of(
              GlobalExceptionHandler.VALIDATION_FAILED_TITLE,
              InvalidSortException.TITLE,
              HttpStatus.BAD_REQUEST.getReasonPhrase()
          ),
          exampleDetail(GlobalExceptionHandler.VALIDATION_FAILED_DETAIL)
      );
      addProblem(
          components,
          "JobApplicationNotFound",
          "No such job application, or it belongs to another user (the two are deliberately "
              + "indistinguishable). The detail names the id.",
          HttpStatus.NOT_FOUND,
          List.of(JobApplicationNotFoundException.TITLE),
          exampleDetail(
              new JobApplicationNotFoundException(UUID.fromString(ApiExamples.JOB_APPLICATION_ID)).getMessage()
          )
      );
      addProblem(
          components,
          "NoteNotFound",
          "No such note or job application, or it belongs to another user (the two are deliberately "
              + "indistinguishable). The title says which was missing, the detail names its id.",
          HttpStatus.NOT_FOUND,
          List.of(JobApplicationNotFoundException.TITLE, NoteNotFoundException.TITLE),
          exampleDetail(new NoteNotFoundException(UUID.fromString(ApiExamples.NOTE_ID)).getMessage())
      );
      addProblem(
          components,
          "EmailConflict",
          "The email is already registered. The detail names it.",
          HttpStatus.CONFLICT,
          List.of(EmailAlreadyUsedException.TITLE),
          exampleDetail(new EmailAlreadyUsedException(ApiExamples.EMAIL).getMessage())
      );
      addProblem(
          components,
          "InvalidCredentials",
          "Wrong email or password (the message never says which).",
          HttpStatus.UNAUTHORIZED,
          List.of(GlobalExceptionHandler.AUTHENTICATION_FAILED_TITLE),
          fixedDetail(InvalidCredentialsException.DETAIL)
      );
      addProblem(
          components,
          "InvalidRefreshToken",
          "The refresh token is unknown, expired, or was already used. Reusing a used token "
              + "revokes its whole token family.",
          HttpStatus.UNAUTHORIZED,
          List.of(GlobalExceptionHandler.AUTHENTICATION_FAILED_TITLE),
          fixedDetail(InvalidRefreshTokenException.DETAIL)
      );

      ApiResponse invalidRefreshCookie = addProblem(
          components,
          "InvalidRefreshCookie",
          "The refresh_token cookie is missing, unknown, expired, or was already used. Reusing a used token "
              + "revokes its whole token family. The cookie is cleared, so send the user to the login screen.",
          HttpStatus.UNAUTHORIZED,
          List.of(GlobalExceptionHandler.AUTHENTICATION_FAILED_TITLE),
          fixedDetail(InvalidRefreshTokenException.DETAIL)
      );
      invalidRefreshCookie.addHeaderObject(
          HttpHeaders.SET_COOKIE,
          new Header()
              .description(WebAuthController.CLEARED_SET_COOKIE_DESCRIPTION)
              .schema(new StringSchema())
      );

      ApiResponse tooManyRequests = addProblem(
          components,
          "TooManyRequests",
          "Too many attempts from this client address. Wait the number of seconds in Retry-After, then try again.",
          HttpStatus.TOO_MANY_REQUESTS,
          List.of(HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase()),
          fixedDetail(TooManyRequestsException.DETAIL)
      );
      tooManyRequests.addHeaderObject(
          HttpHeaders.RETRY_AFTER,
          new Header()
              .description("Whole seconds until the next request from this address is accepted")
              .schema(new IntegerSchema().minimum(BigDecimal.ONE).example(ApiExamples.RETRY_AFTER_SECONDS))
      );

      // The users/me case is untested: no route deletes a user, so no test can produce it
      ApiResponse unauthorized = addProblem(
          components,
          "Unauthorized",
          "Missing, invalid or expired access token. On /users/me, a valid token whose user no longer exists "
              + "gets the same title, with a detail naming the user and without the WWW-Authenticate header. "
              + "Either way, send the user to the login screen.",
          HttpStatus.UNAUTHORIZED,
          List.of(GlobalExceptionHandler.AUTHENTICATION_FAILED_TITLE),
          exampleDetail(AccessTokenRejectedException.DETAIL)
      );
      unauthorized.addHeaderObject(
          HttpHeaders.WWW_AUTHENTICATE,
          new Header()
              .description(
                  "Sent when the token is missing or invalid: a Bearer challenge, which names the error when a "
                      + "token was sent"
              )
              .schema(
                  new StringSchema()
                      .example("Bearer resource_metadata=\"https://example.com/.well-known/oauth-protected-resource\"")
              )
      );

      ApiResponse unsupportedMediaType = addProblem(
          components,
          "UnsupportedMediaType",
          "The request body's Content-Type isn't one this route reads. The detail names it.",
          HttpStatus.UNSUPPORTED_MEDIA_TYPE,
          List.of(HttpStatus.UNSUPPORTED_MEDIA_TYPE.getReasonPhrase()),
          exampleDetail("Content-Type 'text/plain;charset=UTF-8' is not supported.")
      );
      unsupportedMediaType.addHeaderObject(
          HttpHeaders.ACCEPT,
          new Header()
              .description("The media types this route reads")
              .schema(new StringSchema().example("application/json, application/*+json"))
      );
      addProblem(
          components,
          "NotAcceptable",
          "The Accept header asks for a media type this route can't send. Responses are JSON; ask for "
              + "application/json, or send no Accept header.",
          HttpStatus.NOT_ACCEPTABLE,
          List.of(HttpStatus.NOT_ACCEPTABLE.getReasonPhrase()),
          exampleDetail("Acceptable representations: [application/json, application/*+json].")
      );
      addProblem(
          components,
          "InternalServerError",
          "The server failed to handle the request. Nothing about the request was wrong; retrying later may work.",
          HttpStatus.INTERNAL_SERVER_ERROR,
          List.of(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase()),
          fixedDetail(GlobalExceptionHandler.UNEXPECTED_ERROR_DETAIL)
      );
    };
  }

  // Spring answers 406 on any operation that writes a success body (a 204 never negotiates) and 415 on any that reads
  // one, Spring Security's firewall answers 400 to a malformed URL on any operation, and any operation can fail with a
  // 500, so the docs add them from the operation's shape instead of relying on each endpoint to remember them
  @Bean
  public OpenApiCustomizer errorsAnyOperationCanReturn() {
    return openApi -> openApi.getPaths()
        .values()
        .stream()
        .flatMap(pathItem -> pathItem.readOperations().stream())
        .forEach(operation -> {
          // An operation that documents its own 400 already refers to BadRequest
          operation.getResponses().putIfAbsent("400", new ApiResponse().$ref(BAD_REQUEST));
          if (returnsABody(operation)) {
            operation.getResponses().addApiResponse("406", new ApiResponse().$ref(NOT_ACCEPTABLE));
          }
          if (operation.getRequestBody() != null) {
            operation.getResponses().addApiResponse("415", new ApiResponse().$ref(UNSUPPORTED_MEDIA_TYPE));
          }
          operation.getResponses().addApiResponse("500", new ApiResponse().$ref(INTERNAL_SERVER_ERROR));
        });
  }

  @Bean
  public OpenApiCustomizer orderedPaths() {
    return openApi -> {
      Paths paths = openApi.getPaths();
      Map<String, PathItem> copy = new LinkedHashMap<>(paths);
      paths.clear();
      copy.entrySet()
          .stream()
          .sorted(
              Comparator.comparingInt((Map.Entry<String, PathItem> entry) -> tagIndex(entry.getValue()))
                  .thenComparing(Map.Entry::getKey)
          )
          .forEach(entry -> paths.addPathItem(entry.getKey(), entry.getValue()));
    };
  }

  private static boolean returnsABody(Operation operation) {
    return operation.getResponses()
        .entrySet()
        .stream()
        .anyMatch(response -> isSuccessStatus(response.getKey()) && response.getValue().getContent() != null);
  }

  /** OpenAPI keys responses by status code as a string ("200", "404"); success is any 2xx. */
  private static boolean isSuccessStatus(String statusCode) {
    return statusCode.startsWith("2");
  }

  private static int tagIndex(PathItem pathItem) {
    return pathItem.readOperations()
        .stream()
        .flatMap(operation -> operation.getTags() == null ? Stream.<String>empty() : operation.getTags().stream())
        .mapToInt(TAG_ORDER::indexOf)
        .filter(index -> index >= 0)
        .min()
        .orElse(TAG_ORDER.size());
  }

  /**
   * Adds the response and its own schema: the shared Problem fields, plus an inline overlay with the exact status and
   * title(s), and the detail as a constant where it never changes. Clients that generate types keep only
   * schema-property const, enum and example, so the values go on the schema rather than on the response. The overlay
   * stays inline because a named one would be a second component that the docs check closes to its own fields.
   */
  private static ApiResponse addProblem(
      Components components,
      String name,
      String description,
      HttpStatus status,
      List<String> titles,
      Schema<String> detail
  ) {
    StringSchema title = new StringSchema();
    if (titles.size() == 1) {
      title._const(titles.getFirst());
    } else {
      title._enum(titles);
    }
    Schema<Object> overlay = new ObjectSchema()
        .addProperty("status", new IntegerSchema()._const(status.value()))
        .addProperty("title", title)
        .addProperty("detail", detail);
    String schemaName = name + "Problem";
    components.addSchemas(
        schemaName,
        new Schema<Object>().allOf(List.of(new Schema<Object>().$ref(PROBLEM_SCHEMA_REF), overlay))
    );

    ApiResponse response = new ApiResponse()
        .description(description)
        .content(
            new Content().addMediaType(
                org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                new MediaType().schema(new Schema<Object>().$ref(SCHEMAS_PREFIX + schemaName))
            )
        );
    components.addResponses(name, response);
    return response;
  }

  private static Schema<String> fixedDetail(String detail) {
    return new StringSchema()._const(detail);
  }

  private static Schema<String> exampleDetail(String example) {
    return new StringSchema().example(example);
  }
}
