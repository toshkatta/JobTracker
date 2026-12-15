package com.todoratanasov.jobtracker;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import tools.jackson.databind.JsonNode;

public class OpenApiDocsTest extends AbstractIntegrationTest {

  private static final String REQUEST_SALARY = "$.components.schemas.JobApplicationRequest.properties.salary";
  private static final String NOTE_PUT = "$.paths['/api/job-applications/{jobApplicationId}/notes/{noteId}'].put";

  private JsonNode componentSchema(String name) throws Exception {
    return docsRoot().path("components").path("schemas").path(name);
  }

  /** Every operation in the docs, keyed "method path" so a failure names the operation rather than printing it. */
  private static Map<String, JsonNode> operationsByName(JsonNode root) {
    Map<String, JsonNode> operations = new TreeMap<>();
    root.path("paths")
        .properties()
        .forEach(
            path -> path.getValue()
                .properties()
                .forEach(operation -> operations.put(operation.getKey() + " " + path.getKey(), operation.getValue()))
        );
    return operations;
  }

  /** The response each operation that lists this status refers to, keyed like {@link #operationsByName}. */
  private static Map<String, String> responseRefs(Map<String, JsonNode> operations, String status) {
    Map<String, String> refs = new TreeMap<>();
    operations.forEach((name, operation) -> {
      JsonNode response = operation.path("responses").path(status);
      if (!response.isMissingNode()) {
        refs.put(name, response.path("$ref").asString());
      }
    });
    return refs;
  }

  /** The given response for exactly the operations that match, keyed like {@link #operationsByName}. */
  private static Map<String, String> sameRefFor(
      Map<String, JsonNode> operations,
      Predicate<JsonNode> matches,
      String ref
  ) {
    Map<String, String> refs = new TreeMap<>();
    operations.forEach((name, operation) -> {
      if (matches.test(operation)) {
        refs.put(name, ref);
      }
    });
    return refs;
  }

  private static boolean returnsABody(JsonNode operation) {
    return successContents(operation).findAny().isPresent();
  }

  private static Stream<JsonNode> successContents(JsonNode operation) {
    return operation.path("responses")
        .properties()
        .stream()
        .filter(response -> isSuccessStatus(response.getKey()))
        .map(response -> response.getValue().path("content"))
        .filter(content -> !content.isMissingNode());
  }

  /** OpenAPI keys responses by status code as a string ("200", "404"); success is any 2xx. */
  private static boolean isSuccessStatus(String statusCode) {
    return statusCode.startsWith("2");
  }

  static Stream<Arguments> errorResponses() {
    String authenticationFailed = "Authentication failed";
    return Stream.of(
        Arguments.of("BadRequest", 400, List.of("Validation failed", "Invalid sort parameter", "Bad Request"), null),
        Arguments.of("Unauthorized", 401, List.of(authenticationFailed), null),
        Arguments.of("InvalidCredentials", 401, List.of(authenticationFailed), "Invalid email or password"),
        Arguments.of("InvalidRefreshToken", 401, List.of(authenticationFailed), "Invalid refresh token"),
        Arguments.of("InvalidRefreshCookie", 401, List.of(authenticationFailed), "Invalid refresh token"),
        Arguments.of("JobApplicationNotFound", 404, List.of("Job application not found"), null),
        Arguments.of("NoteNotFound", 404, List.of("Job application not found", "Note not found"), null),
        Arguments.of("EmailConflict", 409, List.of("Email already registered"), null),
        Arguments.of("UnsupportedMediaType", 415, List.of("Unsupported Media Type"), null),
        Arguments.of("NotAcceptable", 406, List.of("Not Acceptable"), null),
        Arguments.of("InternalServerError", 500, List.of("Internal Server Error"), "An unexpected error occurred")
    );
  }

  /**
   * Values the parameter's schema refuses, built from that schema: what a client's generated types would never send,
   * and the server must answer with a 400 rather than read some other way.
   */
  private static List<String> refusedValues(JsonNode schema) {
    JsonNode scalar = typeOf(schema).equals("array") ? schema.path("items") : schema;
    List<String> values = new ArrayList<>();
    switch (typeOf(scalar)) {
      case "integer" -> {
        values.addAll(List.of("0x1F", "#1F", " 5", "1.5", "five", "3000000000"));
        if (scalar.has("minimum")) {
          values.add(String.valueOf(scalar.path("minimum").asLong() - 1));
        }
        if (scalar.has("maximum")) {
          values.add(String.valueOf(scalar.path("maximum").asLong() + 1));
        }
      }
      case "boolean" -> values.addAll(List.of("yes", "on", "1", "TRUE"));
      case "string" -> {
        if (scalar.path("format").asString().equals("date-time")) {
          values.addAll(List.of("20261101", "1764547200000", "2026-11-01", "2026-11-01T00:00:00"));
        }
        if (scalar.has("maxLength")) {
          values.add("a".repeat(scalar.path("maxLength").asInt() + 1));
        }
      }
      default -> {
      }
    }
    if (scalar.has("enum")) {
      values.add("NOT_LISTED");
    }
    return values;
  }

  /** The schema's one type; a list of types (a nullable one) is openApiDocs_documentNoQueryParameterAsNullable's. */
  private static String typeOf(JsonNode schema) {
    return schema.path("type").isString() ? schema.path("type").asString() : "";
  }

  @Test
  void openApiDocs_arePublic_andDescribeTheRealRoutes() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/job-applications']").exists())
        .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
        .andExpect(jsonPath("$.paths['/api/auth/web/login'].post.tags[0]").value("Authentication"))
        .andExpect(jsonPath("$.paths['/api/auth/web/login'].post.responses['200'].headers['Set-Cookie']").exists())
        .andExpect(
            jsonPath("$.paths['/api/auth/web/login'].post.responses['200'].content.*.schema.$ref")
                .value(hasItem("#/components/schemas/WebTokenResponse"))
        )
        .andExpect(jsonPath("$.components.schemas.WebTokenResponse.properties.refreshToken").doesNotExist())
        .andExpect(jsonPath("$.paths['/api/auth/web/refresh'].post.tags[0]").value("Authentication"))
        .andExpect(jsonPath("$.paths['/api/auth/web/refresh'].post.responses['200'].headers['Set-Cookie']").exists())
        .andExpect(
            jsonPath("$.paths['/api/auth/web/refresh'].post.responses['401'].$ref")
                .value("#/components/responses/InvalidRefreshCookie")
        )
        .andExpect(jsonPath("$.paths['/api/auth/web/logout'].post.tags[0]").value("Authentication"))
        .andExpect(jsonPath("$.paths['/api/auth/web/logout'].post.responses['204'].headers['Set-Cookie']").exists())
        .andExpect(jsonPath("$.components.responses.InvalidRefreshCookie.headers['Set-Cookie']").exists())
        .andExpect(
            jsonPath("$.components.responses.InvalidRefreshCookie.content.*.schema.$ref")
                .value(hasItem("#/components/schemas/InvalidRefreshCookieProblem"))
        )
        .andExpect(jsonPath("$.paths['/api/users/me'].get.tags[0]").value("Users"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
        .andExpect(jsonPath("$.paths['/api/job-applications/{id}'].get.responses['200']").exists())
        .andExpect(jsonPath("$.paths['/api/job-applications/{id}'].get.responses['404']").exists())
        .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['401']").exists())
        .andExpect(jsonPath(NOTE_PUT + ".tags[0]").value("Notes"))
        .andExpect(jsonPath(NOTE_PUT + ".summary").value("Edit a note"))
        .andExpect(jsonPath(NOTE_PUT + ".responses['200']").exists())
        .andExpect(jsonPath(NOTE_PUT + ".responses['400']").exists())
        .andExpect(jsonPath(NOTE_PUT + ".responses['404']").exists())
        .andExpect(jsonPath("$.components.schemas.Problem").exists());
  }

  @Test
  void openApiDocs_describeA429WithRetryAfter_onBothLoginsAndRegistration() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.paths['/api/auth/register'].post.responses['429'].$ref")
                .value("#/components/responses/TooManyRequests")
        )
        .andExpect(
            jsonPath("$.paths['/api/auth/login'].post.responses['429'].$ref")
                .value("#/components/responses/TooManyRequests")
        )
        .andExpect(
            jsonPath("$.paths['/api/auth/web/login'].post.responses['429'].$ref")
                .value("#/components/responses/TooManyRequests")
        )
        .andExpect(jsonPath("$.components.responses.TooManyRequests.headers['Retry-After']").exists());
  }

  // Every 401 is problem+json, so protected routes share one documented 401. The users/me deleted-user case gets
  // the same body; it can't be produced in a test, since no route deletes a user.
  @Test
  void openApiDocs_describeOneProblem401ForEveryProtectedRoute() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.paths['/api/users/me'].get.responses['401'].$ref").value("#/components/responses/Unauthorized")
        )
        .andExpect(
            jsonPath("$.components.responses.Unauthorized.content['application/problem+json'].schema.$ref")
                .value("#/components/schemas/UnauthorizedProblem")
        )
        .andExpect(jsonPath("$.components.responses.Unauthorized.headers['WWW-Authenticate']").exists())
        .andExpect(jsonPath("$.components.responses.UnauthorizedOrUserMissing").doesNotExist());
  }

  // Spring answers 415 wherever it reads a body, so exactly the operations with a request body list it
  @Test
  void openApiDocs_list415OnEveryOperationWithABody_andNowhereElse() throws Exception {
    JsonNode root = docsRoot();
    Map<String, JsonNode> operations = operationsByName(root);
    Map<String, String> withABody = sameRefFor(
        operations,
        operation -> operation.has("requestBody"),
        "#/components/responses/UnsupportedMediaType"
    );

    assertThat(withABody).isNotEmpty().hasSizeLessThan(operations.size());
    assertThat(responseRefs(operations, "415")).isEqualTo(withABody);
    JsonNode unsupportedMediaType = root.at("/components/responses/UnsupportedMediaType");
    assertThat(unsupportedMediaType.at("/content/application~1problem+json/schema/$ref").asString())
        .isEqualTo("#/components/schemas/UnsupportedMediaTypeProblem");
    assertThat(unsupportedMediaType.path("headers").has("Accept")).isTrue();
    assertThat(unsupportedMediaType.at("/headers/Accept/schema/example").asString()).doesNotContain("yaml");
  }

  // The API speaks JSON only. Spring negotiates the Accept header only when it writes a success body, so exactly the
  // operations that return one can answer 406; a 204 operation never does (probed on both logouts).
  @Test
  void openApiDocs_list406OnEveryOperationReturningABody_andJsonSuccesses() throws Exception {
    JsonNode root = docsRoot();
    Map<String, JsonNode> operations = operationsByName(root);
    Map<String, String> returningABody = sameRefFor(
        operations,
        OpenApiDocsTest::returnsABody,
        "#/components/responses/NotAcceptable"
    );
    Map<String, List<String>> successMediaTypes = new TreeMap<>();
    operations.forEach(
        (name, operation) -> successMediaTypes.put(
            name,
            successContents(operation).flatMap(content -> content.propertyNames().stream()).distinct().toList()
        )
    );

    assertThat(returningABody).isNotEmpty().hasSizeLessThan(operations.size());
    assertThat(responseRefs(operations, "406")).isEqualTo(returningABody);
    assertThat(successMediaTypes).allSatisfy(
        (name, mediaTypes) -> assertThat(mediaTypes).as(name).isSubsetOf("application/json")
    );
    assertThat(root.at("/components/responses/NotAcceptable/content/application~1problem+json/schema/$ref").asString())
        .isEqualTo("#/components/schemas/NotAcceptableProblem");
  }

  @Test
  void openApiDocs_areAlsoServedAsYaml() throws Exception {
    String yaml = mockMvc.perform(get(ApiPaths.API_DOCS + ".yaml"))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();

    assertThat(yaml).startsWith("openapi:");
  }

  @Test
  void openApiDocs_listAllSixJobApplicationStatuses() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.components.schemas.JobApplicationRequest.properties.status.enum")
                .value(contains("APPLIED", "INTERVIEW", "OFFER", "ACCEPTED", "REJECTED", "WITHDRAWN"))
        );
  }

  // The server counts these in code points, as JSON Schema's maxLength does; @Size used to add it to the docs
  @ParameterizedTest
  @CsvSource(
    {
      "JobApplicationRequest, company, 100",
      "JobApplicationRequest, position, 100",
      "NoteRequest, content, 2000",
      "RegisterRequest, email, 255"
    }
  )
  void openApiDocs_giveEachTextFieldItsLengthLimits(String schemaName, String field, int maxLength) throws Exception {
    JsonNode property = componentSchema(schemaName).path("properties").path(field);

    assertThat(property.path("maxLength").asInt()).isEqualTo(maxLength);
    // springdoc derives it from @NotBlank, which refuses an empty value
    assertThat(property.path("minLength").asInt()).isEqualTo(1);
  }

  @Test
  void openApiDocs_listTagsInTheIntendedOrder() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(jsonPath("$.tags[0].name").value("Authentication"))
        .andExpect(jsonPath("$.tags[1].name").value("Users"))
        .andExpect(jsonPath("$.tags[2].name").value("Job applications"))
        .andExpect(jsonPath("$.tags[3].name").value("Notes"));
  }

  // Clients generate their types from this document, so a field the server always sends must be required,
  // or the generated type makes it optional. Comparing with the properties catches a new, unannotated field.
  @ParameterizedTest
  @ValueSource(
      strings = {
        "JobApplicationResponse",
        "NoteResponse",
        "UserResponse",
        "WebTokenResponse",
        "TokenResponse"
      }
  )
  void openApiDocs_markEveryResponseFieldRequired(String schemaName) throws Exception {
    JsonNode schema = componentSchema(schemaName);

    assertThat(schema.path("properties").propertyNames()).isNotEmpty();
    assertThat(schema.path("required").valueStream().map(JsonNode::asString).toList())
        .containsExactlyInAnyOrderElementsOf(schema.path("properties").propertyNames());
  }

  // Error bodies carry title, status and detail, plus errors on validation failures; instance is never sent.
  @Test
  void openApiDocs_describeExactlyTheProblemFieldsTheServerSends() throws Exception {
    JsonNode problem = componentSchema("Problem");

    assertThat(problem.path("properties").propertyNames())
        .containsExactlyInAnyOrder("title", "status", "detail", "errors");
    assertThat(problem.path("required").valueStream().map(JsonNode::asString).toList())
        .containsExactlyInAnyOrder("title", "status", "detail");
    // Each error's own schema carries its values; a generic example here would show on every error's types
    assertThat(List.of("title", "status", "detail"))
        .allSatisfy(field -> assertThat(problem.path("properties").path(field).has("example")).isFalse());
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.components.schemas.ProblemFieldError.required").value(containsInAnyOrder("field", "message"))
        );
  }

  // Type generators keep only schema-property const, enum and example, so each shared error response carries its own
  // schema with the exact title, status and fixed detail for a client's generated types to hold them
  @ParameterizedTest(name = "{0}")
  @MethodSource("errorResponses")
  void openApiDocs_giveEachErrorResponseItsExactTitleStatusAndDetail(
      String response,
      int status,
      List<String> titles,
      @Nullable String detail
  ) throws Exception {
    JsonNode root = docsRoot();
    String schemaName = response + "Problem";

    assertThat(
        root.at("/components/responses/" + response + "/content/application~1problem+json/schema/$ref").asString()
    )
        .isEqualTo("#/components/schemas/" + schemaName);
    JsonNode allOf = root.at("/components/schemas/" + schemaName + "/allOf");
    assertThat(allOf.size()).isEqualTo(2);
    assertThat(allOf.at("/0/$ref").asString()).isEqualTo("#/components/schemas/Problem");
    JsonNode overlay = allOf.at("/1/properties");
    assertThat(overlay.at("/status/const").asInt()).isEqualTo(status);
    if (titles.size() == 1) {
      assertThat(overlay.at("/title/const").asString()).isEqualTo(titles.getFirst());
    } else {
      assertThat(overlay.at("/title/enum").valueStream().map(JsonNode::asString).toList())
          .containsExactlyInAnyOrderElementsOf(titles);
    }
    if (detail == null) {
      assertThat(overlay.at("/detail/const").isMissingNode()).isTrue();
      assertThat(overlay.at("/detail/example").asString()).isNotBlank();
    } else {
      assertThat(overlay.at("/detail/const").asString()).isEqualTo(detail);
    }
  }

  // Any operation can fail unexpectedly, so every one lists the 500
  @Test
  void openApiDocs_list500OnEveryOperation() throws Exception {
    Map<String, JsonNode> operations = operationsByName(docsRoot());

    assertThat(operations).isNotEmpty();
    assertThat(responseRefs(operations, "500"))
        .isEqualTo(sameRefFor(operations, operation -> true, "#/components/responses/InternalServerError"));
  }

  // Spring Security's firewall rejects a malformed URL (a ';' or '//' in the path) on any route, so every one lists the
  // 400
  @Test
  void openApiDocs_list400OnEveryOperation() throws Exception {
    Map<String, JsonNode> operations = operationsByName(docsRoot());

    assertThat(operations).isNotEmpty();
    assertThat(responseRefs(operations, "400"))
        .isEqualTo(sameRefFor(operations, operation -> true, "#/components/responses/BadRequest"));
  }

  // Only the routes that take a noteId can find the job application but not the note
  @Test
  void openApiDocs_referNoteRoutesWithANoteIdToNoteNotFound_andTheRestToJobApplicationNotFound() throws Exception {
    JsonNode root = docsRoot();
    Map<String, String> notFoundByOperation = responseRefs(operationsByName(root), "404");

    String jobApplicationNotFound = "#/components/responses/JobApplicationNotFound";
    String noteNotFound = "#/components/responses/NoteNotFound";
    assertThat(notFoundByOperation).containsExactlyInAnyOrderEntriesOf(
        Map.ofEntries(
            entry("get /api/job-applications/{id}", jobApplicationNotFound),
            entry("put /api/job-applications/{id}", jobApplicationNotFound),
            entry("delete /api/job-applications/{id}", jobApplicationNotFound),
            entry("get /api/job-applications/{jobApplicationId}/notes", jobApplicationNotFound),
            entry("post /api/job-applications/{jobApplicationId}/notes", jobApplicationNotFound),
            entry("put /api/job-applications/{jobApplicationId}/notes/{noteId}", noteNotFound),
            entry("delete /api/job-applications/{jobApplicationId}/notes/{noteId}", noteNotFound)
        )
    );
    assertThat(root.at("/components/responses/NotFound").isMissingNode()).isTrue();
  }

  @Test
  void openApiDocs_describeSalaryAsANullableInteger() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(jsonPath(REQUEST_SALARY + ".type").value(containsInAnyOrder("integer", "null")))
        .andExpect(jsonPath(REQUEST_SALARY + ".format").value("int32"))
        .andExpect(jsonPath(REQUEST_SALARY + ".minimum").value(0))
        .andExpect(
            jsonPath("$.components.schemas.JobApplicationResponse.properties.salary.type")
                .value(containsInAnyOrder("integer", "null"))
        );
  }

  @Test
  void openApiDocs_describeNoteImportanceAsAnOptionalNullableBoolean() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.components.schemas.NoteRequest.properties.important.type")
                .value(containsInAnyOrder("boolean", "null"))
        )
        .andExpect(jsonPath("$.components.schemas.NoteRequest.required").value(contains("content")));
  }

  @Test
  void openApiDocs_describeThePagingBoundsTheListEnforces() throws Exception {
    String list = "$.paths['/api/job-applications'].get.parameters";
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(jsonPath(list + "[?(@.name == 'page')].schema.minimum").value(contains(0)))
        .andExpect(jsonPath(list + "[?(@.name == 'page')].schema.default").value(contains(0)))
        .andExpect(jsonPath(list + "[?(@.name == 'size')].schema.minimum").value(contains(1)))
        .andExpect(jsonPath(list + "[?(@.name == 'size')].schema.maximum").value(contains(100)))
        .andExpect(jsonPath(list + "[?(@.name == 'size')].schema.default").value(contains(20)));
  }

  @Test
  void openApiDocs_keepTheJobApplicationRequestRequiredList() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.components.schemas.JobApplicationRequest.required")
                .value(containsInAnyOrder("company", "position", "status", "appliedOn"))
        );
  }

  @Test
  void everyDocumentedQueryParameter_refusesTheValuesItsSchemaRefuses() throws Exception {
    TestUser user = registerAndLogin();
    List<String> accepted = new ArrayList<>();

    for (var path : docsRoot().path("paths").properties()) {
      JsonNode list = path.getValue().path("get");
      if (path.getKey().contains("{") || list.isMissingNode()) {
        continue;
      }
      for (JsonNode parameter : list.path("parameters")) {
        if (!parameter.path("in").asString().equals("query")) {
          continue;
        }
        String name = parameter.path("name").asString();
        for (String value : refusedValues(parameter.path("schema"))) {
          int status;
          try {
            status = mockMvc.perform(
                get(path.getKey()).queryParam(name, value).header(HttpHeaders.AUTHORIZATION, user.authorization())
            )
                .andReturn()
                .getResponse()
                .getStatus();
          } catch (AssertionError drift) {
            // ResponseMatchesDocs refuses a response the docs don't allow, such as a 200 for an off-schema value
            status = -1;
          }
          if (status != 400) {
            accepted.add("GET " + path.getKey() + "?" + name + "=" + value + " -> " + status);
          }
        }
      }
    }

    assertThat(accepted).as("query values the docs refuse but the server didn't answer with a 400").isEmpty();
  }

  @Test
  void openApiDocs_documentNoQueryParameterAsNullable() throws Exception {
    List<String> nullable = new ArrayList<>();
    operationsByName(docsRoot()).forEach(
        (operation, body) -> body.path("parameters")
            .valueStream()
            .filter(parameter -> parameter.path("in").asString().equals("query"))
            .filter(parameter -> parameter.path("schema").path("type").isArray())
            .forEach(parameter -> nullable.add(operation + " " + parameter.path("name").asString()))
    );

    // A query value is left out or sent as text, never null; @Nullable on a filter component makes springdoc write
    // ["string", "null"]: pin the type with @Parameter(schema = @Schema(type = ...))
    assertThat(nullable).as("query parameters documented with a list of types").isEmpty();
  }
}
