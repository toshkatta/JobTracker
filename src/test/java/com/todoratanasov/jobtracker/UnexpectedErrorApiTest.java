package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import com.todoratanasov.jobtracker.service.AuthService;
import com.todoratanasov.jobtracker.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;

// A real server, because only a servlet container forwards an exception that escapes Spring MVC to /error; MockMvc
// never does
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(
  {
    UnexpectedErrorApiTest.FailingFilterConfig.class,
    UnexpectedErrorApiTest.MisconfiguredController.class
  }
)
public class UnexpectedErrorApiTest extends AbstractIntegrationTest {

  private static final String ME_URL = "/api/users/me";
  // WebConfig prefixes every controller in the application's package with /api, this one included
  private static final String MISSING_PATH_VARIABLE = "/test/missing-path-variable";
  private static final String FAIL_IN_FILTER = "X-Test-Fail-In-Filter";
  private static final ErrorBody UNEXPECTED_ERROR = new ErrorBody(
      "Internal Server Error", "An unexpected error occurred", null
  );
  // The whole body, so a field Spring Boot's default error JSON adds (timestamp, path, error) fails the test
  private static final String UNEXPECTED_ERROR_JSON = """
      {"title": "Internal Server Error", "status": 500, "detail": "An unexpected error occurred"}""";
  private static final String REJECTED_REQUEST_JSON = """
      {"title": "Bad Request", "status": 400, "detail": "The request was rejected"}""";

  @MockitoSpyBean
  private AuthService authService;

  @MockitoSpyBean
  private UserService userService;

  @LocalServerPort
  private int port;

  private final ResponseMatchesDocs responseMatchesDocs;
  private final HttpClient httpClient = HttpClient.newHttpClient();

  @Autowired
  UnexpectedErrorApiTest(ResponseMatchesDocs responseMatchesDocs) {
    this.responseMatchesDocs = responseMatchesDocs;
  }

  /** Throws before Spring MVC runs, so the exception reaches the servlet container, which forwards it to /error. */
  @TestConfiguration
  static class FailingFilterConfig {

    @Bean
    OncePerRequestFilter failingFilter() {
      return new OncePerRequestFilter() {
        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
          if (request.getHeader(FAIL_IN_FILTER) != null) {
            throw new IllegalStateException("Thrown by a test filter");
          }
          chain.doFilter(request, response);
        }
      };
    }
  }

  /**
   * Names a path variable its route doesn't have, so Spring itself answers 500, through ResponseEntityExceptionHandler.
   * Its route is in this context's docs, so ResponseMatchesDocs checks the body like any other.
   */
  @RestController
  static class MisconfiguredController {

    @GetMapping(MISSING_PATH_VARIABLE)
    String missingPathVariable(@PathVariable String id) {
      return id;
    }
  }

  private void assertUnexpectedError(ResultActions result) throws Exception {
    ErrorBody error = readBody(
        result.andExpect(status().isInternalServerError())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)),
        ErrorBody.class
    );
    assertThat(error).isEqualTo(UNEXPECTED_ERROR);
  }

  // MockMvc never forwards to /error, so ResponseMatchesDocs doesn't see these responses on its own
  private void assertDocumentedForwardedProblem(
      String documentedPath, HttpResponse<String> response, int status, String expectedJson
  ) throws Exception {
    assertForwardedProblem(response, status, expectedJson);
    responseMatchesDocs.checkRealServerResponse(response.request().method(), documentedPath, status, response.body());
  }

  // The whole body, against literals
  private void assertForwardedProblem(HttpResponse<String> response, int status, String expectedJson) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE))
        .hasValue(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    assertThat(jsonMapper.readTree(response.body())).isEqualTo(jsonMapper.readTree(expectedJson));
  }

  private HttpResponse<String> sendFailingInFilter(HttpRequest.Builder request) throws Exception {
    return httpClient.send(
        request.header(FAIL_IN_FILTER, "true").build(), HttpResponse.BodyHandlers.ofString()
    );
  }

  private URI serverUri(String path) {
    return URI.create("http://localhost:" + port + path);
  }

  @Test
  void register_whenTheServerFails_returns500_namingNothingInternal() throws Exception {
    doThrow(new IllegalStateException("database password is hunter2")).when(authService).register(any());

    assertUnexpectedError(
        mockMvc.perform(
            post(REGISTER_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(UUID.randomUUID() + "@example.com", PASSWORD))
        )
    );
  }

  @Test
  void me_withValidToken_whenTheServerFails_returns500() throws Exception {
    TestUser user = registerAndLogin();
    doThrow(new IllegalStateException("Thrown by a test spy")).when(userService).findSignedInUser(any());

    assertUnexpectedError(mockMvc.perform(get(ME_URL).header(HttpHeaders.AUTHORIZATION, user.authorization())));
  }

  // Spring's own detail would name the route's internals; the docs promise one fixed detail for every 500
  @Test
  void aServerErrorSpringHandles_returnsTheSameUnexpectedErrorProblem() throws Exception {
    TestUser user = registerAndLogin();

    assertUnexpectedError(
        mockMvc.perform(
            get(ApiPaths.API_PREFIX + MISSING_PATH_VARIABLE).header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
    );
  }

  // The forward to /error has no token, so unless the error dispatch is permitted it is answered as a missing token
  @Test
  void publicRoute_whenAFilterFails_returns500_notAMissingToken() throws Exception {
    HttpResponse<String> response = sendFailingInFilter(
        HttpRequest.newBuilder(serverUri(REGISTER_URL))
            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .POST(HttpRequest.BodyPublishers.ofString(credentials(UUID.randomUUID() + "@example.com", PASSWORD)))
    );

    assertDocumentedForwardedProblem(REGISTER_URL, response, 500, UNEXPECTED_ERROR_JSON);
  }

  // Passed before the error dispatch was permitted too, since the forward carries the token; kept so the fix can't
  // break the authenticated case
  @Test
  void protectedRoute_withValidToken_whenAFilterFails_returns500() throws Exception {
    TestUser user = registerAndLogin();

    HttpResponse<String> response = sendFailingInFilter(
        HttpRequest.newBuilder(serverUri(ME_URL)).header(HttpHeaders.AUTHORIZATION, user.authorization()).GET()
    );

    assertDocumentedForwardedProblem(ME_URL, response, 500, UNEXPECTED_ERROR_JSON);
  }

  // Spring Security's firewall rejects a ';' in the path before any controller runs, and the container forwards its
  // 400 to /error
  @Test
  void publicRoute_withASemicolonInThePath_returnsTheBadRequestProblem() throws Exception {
    HttpResponse<String> response = httpClient.send(
        HttpRequest.newBuilder(serverUri(LOGIN_URL + ";x=1"))
            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .POST(HttpRequest.BodyPublishers.ofString(credentials(UUID.randomUUID() + "@example.com", PASSWORD)))
            .build(),
        HttpResponse.BodyHandlers.ofString()
    );

    assertDocumentedForwardedProblem(LOGIN_URL, response, 400, REJECTED_REQUEST_JSON);
  }

  // The firewall runs before authentication, so a protected route answers the same 400, and its docs must list one
  @Test
  void protectedRoute_withASemicolonInThePath_returnsTheBadRequestProblem() throws Exception {
    TestUser user = registerAndLogin();

    HttpResponse<String> response = httpClient.send(
        HttpRequest.newBuilder(serverUri(ME_URL + ";x=1")).header(HttpHeaders.AUTHORIZATION, user.authorization())
            .GET()
            .build(),
        HttpResponse.BodyHandlers.ofString()
    );

    assertDocumentedForwardedProblem(ME_URL, response, 400, REJECTED_REQUEST_JSON);
  }

  // Nothing was forwarded, so Spring Boot's own answer, a 500 with status 999, would page someone for nothing
  @Test
  void errorPath_requestedDirectly_returnsANotFoundProblem() throws Exception {
    TestUser user = registerAndLogin();

    HttpResponse<String> response = httpClient.send(
        HttpRequest.newBuilder(serverUri("/error")).header(HttpHeaders.AUTHORIZATION, user.authorization()).GET()
            .build(),
        HttpResponse.BodyHandlers.ofString()
    );

    assertForwardedProblem(response, 404, """
        {"title": "Not Found", "status": 404, "detail": "The request was rejected"}""");
  }
}
