package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

public class SecurityApiTest extends AbstractIntegrationTest {

  private static final String JOB_APPLICATIONS_URL = ApiPaths.API_PREFIX + ApiPaths.JOB_APPLICATIONS;

  // Rejected by the JWT decoder like an expired token: on a protected route it gets the 401 problem
  private static final String STALE_AUTHORIZATION = "Bearer not-a-real-token";
  private static final String TOKEN_PROBLEM_DETAIL = "Missing, invalid or expired access token";

  @Test
  void protectedEndpoint_withoutToken_returnsAProblem_titledLikeAFailedLogin() throws Exception {
    ErrorBody failedLogin = readBody(
        mockMvc
            .perform(
                post(LOGIN_URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials("nobody@example.com", "wrong-password"))
            )
            .andExpect(status().isUnauthorized()),
        ErrorBody.class
    );

    ErrorBody problem = readBody(
        mockMvc.perform(get(JOB_APPLICATIONS_URL))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer resource_metadata="))),
        ErrorBody.class
    );

    assertThat(problem).isEqualTo(new ErrorBody(failedLogin.title(), TOKEN_PROBLEM_DETAIL, null));
  }

  @Test
  void protectedEndpoint_withTamperedToken_returnsTheSameProblem_andNamesTheErrorInTheChallenge() throws Exception {
    TestUser user = registerAndLogin();
    String withoutToken = mockMvc.perform(get(JOB_APPLICATIONS_URL))
        .andReturn()
        .getResponse()
        .getContentAsString();

    String tampered = mockMvc.perform(
        get(JOB_APPLICATIONS_URL).header(HttpHeaders.AUTHORIZATION, user.authorization() + "x")
    )
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("error=\"invalid_token\"")))
        .andReturn()
        .getResponse()
        .getContentAsString();

    assertThat(tampered).isEqualTo(withoutToken);
  }

  // A client whose access token has expired calls these routes to get a new one, often with the stale token still
  // attached; a public route doesn't need a token, so it must not reject one
  @Test
  void login_withAStaleBearerHeader_ignoresTheHeader() throws Exception {
    TestUser user = registerAndLogin();

    TokenBody tokens = readBody(
        mockMvc
            .perform(
                post(LOGIN_URL)
                    .header(HttpHeaders.AUTHORIZATION, STALE_AUTHORIZATION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials(user.email(), PASSWORD))
            )
            .andExpect(status().isOk()),
        TokenBody.class
    );

    assertThat(tokens.accessToken()).isNotBlank();
  }

  @Test
  void webRefresh_withAStaleBearerHeader_ignoresTheHeader() throws Exception {
    WebTokenBody token = readBody(
        mockMvc
            .perform(
                post(WEB_REFRESH_URL)
                    .header(HttpHeaders.AUTHORIZATION, STALE_AUTHORIZATION)
                    .cookie(new Cookie(REFRESH_COOKIE, webLoginCookie()))
            )
            .andExpect(status().isOk()),
        WebTokenBody.class
    );

    assertThat(token.accessToken()).isNotBlank();
  }

  @Test
  void actuatorHealth_withAStaleBearerHeader_ignoresTheHeader() throws Exception {
    mockMvc.perform(get(ApiPaths.ACTUATOR_HEALTH).header(HttpHeaders.AUTHORIZATION, STALE_AUTHORIZATION))
        .andExpect(status().isOk());
  }

  @Test
  void actuatorHealth_isPublic_andReportsUp() throws Exception {
    mockMvc.perform(get(ApiPaths.ACTUATOR_HEALTH))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }
}
