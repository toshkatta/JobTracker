package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@ActiveProfiles("test")
// A failing test would otherwise print every request and response, /docs included; add andDo(print()) to one test
// when you need them.
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import(
  {
    ResponseMatchesDocs.Config.class,
    CleanDatabaseFirst.class
  }
)
abstract class AbstractIntegrationTest {

  protected static final String REGISTER_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.REGISTER;
  protected static final String LOGIN_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.LOGIN;
  protected static final String REFRESH_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.REFRESH;
  protected static final String LOGOUT_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.LOGOUT;
  protected static final String WEB_LOGIN_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.WEB + ApiPaths.LOGIN;
  protected static final String WEB_REFRESH_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.WEB + ApiPaths.REFRESH;
  protected static final String WEB_LOGOUT_URL = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.WEB + ApiPaths.LOGOUT;
  protected static final String NOTES_URL = ApiPaths.API_PREFIX + ApiPaths.JOB_APPLICATION_NOTES;
  protected static final String NOTE_URL = NOTES_URL + "/{id}";

  // Test-local views of the JSON the API returns. Deliberately NOT the production DTOs,
  // so a renamed field in the real response makes these tests fail.
  record UserBody(UUID id, String email) {
  }

  record TokenBody(String accessToken, String refreshToken) {
  }

  record WebTokenBody(String accessToken, String tokenType, long expiresIn) {
  }

  record FieldErrorBody(String field, String message) {
  }

  record ErrorBody(String title, String detail, List<FieldErrorBody> errors) {
  }

  record NoteBody(
      UUID id,
      UUID jobApplicationId,
      String content,
      boolean important,
      Instant createdAt,
      Instant updatedAt
  ) {
  }

  protected static final String PASSWORD = "Asd-qwe-123";
  protected static final String REFRESH_COOKIE = "refresh_token";

  // Reused across runs where ~/.testcontainers.properties sets testcontainers.reuse.enable=true, which saves ~10 s
  // of container start per run; elsewhere (CI) a fresh container as before. The label gives each checkout its own
  // container, and CleanDatabaseFirst gives every run an empty schema.
  @ServiceConnection
  static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18")
      .withReuse(true)
      .withLabel("jobtracker.checkout", System.getProperty("user.dir"));

  static {
    postgres.start();
  }

  @Autowired
  protected MockMvc mockMvc;

  @Autowired
  protected JsonMapper jsonMapper;

  /** The OpenAPI document the server serves at {@code /docs}. */
  protected ObjectNode docsRoot() throws Exception {
    return (ObjectNode) jsonMapper.readTree(
        mockMvc.perform(get(ApiPaths.API_DOCS)).andReturn().getResponse().getContentAsString()
    );
  }

  protected <T> T readBody(ResultActions result, Class<T> type) throws Exception {
    return readBody(result.andReturn(), type);
  }

  protected <T> T readBody(MvcResult result, Class<T> type) throws Exception {
    return jsonMapper.readValue(result.getResponse().getContentAsString(), type);
  }

  protected NoteBody createNote(TestUser user, UUID jobApplicationId, String content, boolean important)
      throws Exception {
    return readBody(
        mockMvc.perform(
            post(NOTES_URL, jobApplicationId)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content": "%s", "important":%b}""".formatted(content, important))
        )
            .andExpect(status().isCreated()),
        NoteBody.class
    );
  }

  protected ResultActions editNote(TestUser user, UUID jobApplicationId, UUID noteId, String noteJson)
      throws Exception {
    return mockMvc.perform(
        put(NOTE_URL, jobApplicationId, noteId)
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
            .contentType(MediaType.APPLICATION_JSON)
            .content(noteJson)
    );
  }

  protected ResultActions postRefresh(String refreshToken) throws Exception {
    return mockMvc.perform(
        post(REFRESH_URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshTokenJson(refreshToken))
    );
  }

  protected ResultActions postWebLogin(String email, String password) throws Exception {
    return mockMvc.perform(
        post(WEB_LOGIN_URL).contentType(MediaType.APPLICATION_JSON).content(credentials(email, password))
    );
  }

  protected ResultActions postWebRefresh(String cookieValue) throws Exception {
    return mockMvc.perform(post(WEB_REFRESH_URL).cookie(new Cookie(REFRESH_COOKIE, cookieValue)));
  }

  protected ResultActions postWebLogout(String cookieValue) throws Exception {
    return mockMvc.perform(post(WEB_LOGOUT_URL).cookie(new Cookie(REFRESH_COOKIE, cookieValue)));
  }

  /** Logs a new user in through web login and returns the refresh cookie value it set. */
  protected String webLoginCookie() throws Exception {
    MvcResult result = postWebLogin(registerUser(), PASSWORD).andExpect(status().isOk()).andReturn();
    return refreshCookieValue(result);
  }

  protected static String refreshCookieValue(MvcResult result) {
    String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
    assertThat(setCookie).startsWith(REFRESH_COOKIE + "=");
    return setCookie.substring(REFRESH_COOKIE.length() + 1, setCookie.indexOf(';'));
  }

  protected static void assertClearsTheRefreshCookie(ResultActions result) {
    assertThat(result.andReturn().getResponse().getHeader(HttpHeaders.SET_COOKIE))
        .startsWith(REFRESH_COOKIE + "=;")
        .contains("Path=/api/auth/web;")
        .contains("Max-Age=0;");
  }

  /** A JSON request sent from this client address, which the rate limits count by. */
  protected static MockHttpServletRequestBuilder from(String address, MockHttpServletRequestBuilder request) {
    return request.contentType(MediaType.APPLICATION_JSON).with(remoteAddress(address));
  }

  private static RequestPostProcessor remoteAddress(String address) {
    return request -> {
      request.setRemoteAddr(address);
      return request;
    };
  }

  protected static String refreshTokenJson(String refreshToken) {
    return """
        {"refreshToken": "%s"}""".formatted(refreshToken);
  }

  protected static String credentials(String email, String password) {
    return """
        {"email": "%s", "password": "%s"}""".formatted(email, password);
  }

  /** An email no user has yet. */
  protected static String newEmail() {
    return UUID.randomUUID() + "@example.com";
  }

  /** Registers a new user with {@link #PASSWORD} and returns their email. */
  protected String registerUser() throws Exception {
    String email = newEmail();
    register(email);
    return email;
  }

  /** Registers a user with this email and {@link #PASSWORD}, and returns the registration response. */
  protected UserBody register(String email) throws Exception {
    return readBody(
        mockMvc
            .perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(credentials(email, PASSWORD)))
            .andExpect(status().isCreated()),
        UserBody.class
    );
  }

  protected TestUser registerAndLogin() throws Exception {
    return registerAndLogin(newEmail());
  }

  /** Registers a user with this email (as typed) and {@link #PASSWORD}, then logs them in. */
  protected TestUser registerAndLogin(String email) throws Exception {
    UserBody user = register(email);

    TokenBody token = readBody(
        mockMvc.perform(post(LOGIN_URL).contentType(MediaType.APPLICATION_JSON).content(credentials(email, PASSWORD)))
            .andExpect(status().isOk()),
        TokenBody.class
    );

    return new TestUser(user.id(), email, token.accessToken(), token.refreshToken());
  }
}
