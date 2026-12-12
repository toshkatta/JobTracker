package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

public class WebAuthApiTest extends AbstractIntegrationTest {

  // app.jwt.ttl and app.jwt.refresh-ttl in application-test.properties
  private static final long FIFTEEN_MINUTES_IN_SECONDS = 900;
  private static final long SEVEN_DAYS_IN_SECONDS = 604_800;

  private static void assertSetsTheRefreshCookie(MvcResult result) {
    assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
        .matches(REFRESH_COOKIE + "=[^;]+;.*")
        .contains("HttpOnly")
        .contains("Secure")
        .contains("SameSite=Strict")
        .contains("Path=/api/auth/web;")
        .contains("Max-Age=" + SEVEN_DAYS_IN_SECONDS + ";");
  }

  @Test
  void webLogin_returnsAccessTokenInBody_andNoRefreshToken() throws Exception {
    String email = registerUser();

    MvcResult result = postWebLogin(email, PASSWORD).andExpect(status().isOk()).andReturn();
    WebTokenBody body = readBody(result, WebTokenBody.class);

    assertThat(body.accessToken()).isNotBlank();
    assertThat(body.tokenType()).isEqualTo("Bearer");
    assertThat(body.expiresIn()).isEqualTo(FIFTEEN_MINUTES_IN_SECONDS);
    // The record would silently ignore an extra field, so check the raw JSON for it
    assertThat(jsonMapper.readTree(result.getResponse().getContentAsString()).has("refreshToken")).isFalse();
  }

  @Test
  void webLogin_setsTheRefreshCookie_withEveryAttribute() throws Exception {
    String email = registerUser();

    assertSetsTheRefreshCookie(postWebLogin(email, PASSWORD).andExpect(status().isOk()).andReturn());
  }

  @Test
  void webLogin_accessTokenWorksOnAProtectedEndpoint() throws Exception {
    String email = registerUser();

    WebTokenBody body = readBody(
        postWebLogin(email, PASSWORD).andExpect(status().isOk()),
        WebTokenBody.class
    );

    mockMvc.perform(get(JobApplicationClient.URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + body.accessToken()))
        .andExpect(status().isOk());
  }

  @Test
  void webLogin_withWrongCredentials_returnsTheSame401AsLogin_andSetsNoCookie() throws Exception {
    String email = registerUser();
    String wrongPassword = "completely-wrong-password";

    String mobile = mockMvc.perform(
        post(LOGIN_URL).contentType(MediaType.APPLICATION_JSON).content(credentials(email, wrongPassword))
    )
        .andExpect(status().isUnauthorized())
        .andReturn()
        .getResponse()
        .getContentAsString();

    String web = postWebLogin(email, wrongPassword)
        .andExpect(status().isUnauthorized())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andReturn()
        .getResponse()
        .getContentAsString();

    assertThat(web).isEqualTo(mobile.replace(LOGIN_URL, WEB_LOGIN_URL));
  }

  @Test
  void webLogin_withBlankFields_returns400AndListsThem() throws Exception {
    ErrorBody error = readBody(
        postWebLogin("", "").andExpect(status().isBadRequest())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE)),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactlyInAnyOrder("email", "password");
  }

  @Test
  void webRefresh_withTheLoginCookie_returnsAnAccessToken_andRotatesTheCookie() throws Exception {
    String loginCookie = webLoginCookie();

    MvcResult result = postWebRefresh(loginCookie).andExpect(status().isOk()).andReturn();
    WebTokenBody body = readBody(result, WebTokenBody.class);

    assertThat(body.accessToken()).isNotBlank();
    assertThat(body.tokenType()).isEqualTo("Bearer");
    assertThat(body.expiresIn()).isEqualTo(FIFTEEN_MINUTES_IN_SECONDS);
    assertThat(jsonMapper.readTree(result.getResponse().getContentAsString()).has("refreshToken")).isFalse();

    assertThat(refreshCookieValue(result)).isNotEqualTo(loginCookie);
    assertSetsTheRefreshCookie(result);
  }

  @Test
  void webRefresh_accessTokenWorksOnAProtectedEndpoint() throws Exception {
    WebTokenBody body = readBody(postWebRefresh(webLoginCookie()).andExpect(status().isOk()), WebTokenBody.class);

    mockMvc.perform(get(JobApplicationClient.URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + body.accessToken()))
        .andExpect(status().isOk());
  }

  @Test
  void webRefresh_tokenReuse_returns401_andRevokesTheTokenFamily() throws Exception {
    String loginCookie = webLoginCookie();
    String newestCookie = refreshCookieValue(postWebRefresh(loginCookie).andExpect(status().isOk()).andReturn());

    assertClearsTheRefreshCookie(postWebRefresh(loginCookie).andExpect(status().isUnauthorized()));

    postWebRefresh(newestCookie).andExpect(status().isUnauthorized());
  }

  @Test
  void webRefresh_withoutACookie_returnsTheSame401AsRefresh_andClearsTheCookie() throws Exception {
    String mobile = postRefresh("not-a-real-token")
        .andExpect(status().isUnauthorized())
        .andReturn()
        .getResponse()
        .getContentAsString();

    ResultActions result = mockMvc.perform(post(WEB_REFRESH_URL))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

    assertThat(result.andReturn().getResponse().getContentAsString())
        .isEqualTo(mobile.replace(REFRESH_URL, WEB_REFRESH_URL));
    assertClearsTheRefreshCookie(result);
  }

  @Test
  void webRefresh_withAnUnknownCookie_returns401_andClearsTheCookie() throws Exception {
    assertClearsTheRefreshCookie(postWebRefresh("not-a-real-token").andExpect(status().isUnauthorized()));
  }

  @Test
  void webLogout_withTheLoginCookie_returns204_andClearsTheCookie() throws Exception {
    assertClearsTheRefreshCookie(postWebLogout(webLoginCookie()).andExpect(status().isNoContent()));
  }

  @Test
  void webLogout_revokesTheTokenFamily_soTheCookieNoLongerRefreshes() throws Exception {
    String loginCookie = webLoginCookie();
    String rotatedCookie = refreshCookieValue(postWebRefresh(loginCookie).andExpect(status().isOk()).andReturn());

    postWebLogout(rotatedCookie).andExpect(status().isNoContent());

    postWebRefresh(rotatedCookie).andExpect(status().isUnauthorized());
  }

  @Test
  void webLogout_withoutACookie_returns204_andStillClearsTheCookie() throws Exception {
    assertClearsTheRefreshCookie(mockMvc.perform(post(WEB_LOGOUT_URL)).andExpect(status().isNoContent()));
  }

  @Test
  void webLogout_withAnUnknownCookie_returns204_andClearsTheCookie() throws Exception {
    assertClearsTheRefreshCookie(postWebLogout("not-a-real-token").andExpect(status().isNoContent()));
  }
}
