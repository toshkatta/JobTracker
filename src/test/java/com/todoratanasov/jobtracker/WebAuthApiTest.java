package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

public class WebAuthApiTest extends AbstractIntegrationTest {

  // app.jwt.refresh-ttl=P7D
  private static final long SEVEN_DAYS_IN_SECONDS = 604_800;

  private ResultActions postWebLogin(String body) throws Exception {
    return mockMvc.perform(post(WEB_LOGIN_URL).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  @Test
  void webLogin_returnsAccessTokenInBody_andNoRefreshToken() throws Exception {
    String email = registerUser();

    MvcResult result = postWebLogin(credentials(email, PASSWORD)).andExpect(status().isOk()).andReturn();
    WebTokenBody body = readBody(result, WebTokenBody.class);

    assertThat(body.accessToken()).isNotBlank();
    assertThat(body.tokenType()).isEqualTo("Bearer");
    assertThat(body.expiresIn()).isEqualTo(900);
    // The record would silently ignore an extra field, so check the raw JSON for it
    assertThat(jsonMapper.readTree(result.getResponse().getContentAsString()).has("refreshToken")).isFalse();
  }

  @Test
  void webLogin_setsTheRefreshCookie_withEveryAttribute() throws Exception {
    String email = registerUser();

    String setCookie = postWebLogin(credentials(email, PASSWORD))
        .andExpect(status().isOk())
        .andReturn().getResponse().getHeader(HttpHeaders.SET_COOKIE);

    assertThat(setCookie).isNotNull();
    assertThat(setCookie).matches("refresh_token=[^;]+;.*");
    assertThat(setCookie)
        .contains("HttpOnly")
        .contains("Secure")
        .contains("SameSite=Strict")
        .contains("Path=/api/auth/web;")
        .contains("Max-Age=" + SEVEN_DAYS_IN_SECONDS + ";");
  }

  @Test
  void webLogin_accessTokenWorksOnAProtectedEndpoint() throws Exception {
    String email = registerUser();

    WebTokenBody body = readBody(
        postWebLogin(credentials(email, PASSWORD)).andExpect(status().isOk()), WebTokenBody.class
    );

    mockMvc.perform(get(JobApplicationClient.URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + body.accessToken()))
        .andExpect(status().isOk());
  }

  @Test
  void webLogin_withWrongCredentials_returnsTheSame401AsLogin_andSetsNoCookie() throws Exception {
    String email = registerUser();
    String wrongPassword = credentials(email, "completely-wrong-password");

    String mobile = mockMvc.perform(post(LOGIN_URL).contentType(MediaType.APPLICATION_JSON).content(wrongPassword))
        .andExpect(status().isUnauthorized())
        .andReturn().getResponse().getContentAsString();

    String web = postWebLogin(wrongPassword)
        .andExpect(status().isUnauthorized())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andReturn().getResponse().getContentAsString();

    assertThat(web).isEqualTo(mobile.replace(LOGIN_URL, WEB_LOGIN_URL));
  }

  @Test
  void webLogin_withBlankFields_returns400AndListsThem() throws Exception {
    ErrorBody error = readBody(
        postWebLogin(credentials("", "")).andExpect(status().isBadRequest())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE)),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactlyInAnyOrder("email", "password");
  }
}
