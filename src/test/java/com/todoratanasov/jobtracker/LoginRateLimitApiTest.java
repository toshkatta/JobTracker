package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

// An hour's period, so no token refills while a test runs. The tests share one context, and with it the buckets, so
// each test sends from its own addresses.
@TestPropertySource(
    properties = {
      "app.rate-limit.login.requests=3",
      "app.rate-limit.login.period=PT1H"
    }
)
class LoginRateLimitApiTest extends AbstractIntegrationTest {

  private static final ErrorBody TOO_MANY_REQUESTS = new ErrorBody(
      "Too Many Requests",
      "Too many attempts. Wait the number of seconds in the Retry-After header, then try again.",
      null
  );

  private ResultActions login(String address, String email, String password) throws Exception {
    return mockMvc.perform(from(address, post(LOGIN_URL)).content(credentials(email, password)));
  }

  private ResultActions webLogin(String address, String email, String password) throws Exception {
    return mockMvc.perform(from(address, post(WEB_LOGIN_URL)).content(credentials(email, password)));
  }

  private static MockHttpServletRequestBuilder from(String address, MockHttpServletRequestBuilder request) {
    return request.contentType(MediaType.APPLICATION_JSON).with(remoteAddress(address));
  }

  private static RequestPostProcessor remoteAddress(String address) {
    return request -> {
      request.setRemoteAddr(address);
      return request;
    };
  }

  /** Logs in from this address until the limit of 3 is used up. */
  private void useUpTheLimit(String address, String email) throws Exception {
    for (int i = 0; i < 3; i++) {
      login(address, email, PASSWORD).andExpect(status().isOk());
    }
  }

  private void assertTooManyRequests(ResultActions result) throws Exception {
    MvcResult mvcResult = result
        .andExpect(status().isTooManyRequests())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andReturn();
    assertThat(readBody(mvcResult, ErrorBody.class)).isEqualTo(TOO_MANY_REQUESTS);
    assertThat(Long.parseLong(mvcResult.getResponse().getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1L, 3600L);
  }

  @Test
  void login_fourthFromOneAddress_returns429WithRetryAfter() throws Exception {
    String email = registerUser();
    useUpTheLimit("203.0.113.1", email);

    assertTooManyRequests(login("203.0.113.1", email, PASSWORD));
  }

  @Test
  void login_wrongPasswordsCountTowardTheLimit() throws Exception {
    String email = registerUser();
    for (int i = 0; i < 3; i++) {
      login("203.0.113.2", email, "Wrong-pass-123").andExpect(status().isUnauthorized());
    }

    assertTooManyRequests(login("203.0.113.2", email, PASSWORD));
  }

  @Test
  void login_malformedBodiesCountTowardTheLimit() throws Exception {
    String email = registerUser();
    for (int i = 0; i < 3; i++) {
      mockMvc.perform(from("203.0.113.7", post(LOGIN_URL)).content("{")).andExpect(status().isBadRequest());
    }

    assertTooManyRequests(login("203.0.113.7", email, PASSWORD));
  }

  @Test
  void login_fromAnotherAddress_isStillServed_afterOneIsRefused() throws Exception {
    String email = registerUser();
    useUpTheLimit("203.0.113.3", email);
    login("203.0.113.3", email, PASSWORD).andExpect(status().isTooManyRequests());

    login("203.0.113.4", email, PASSWORD).andExpect(status().isOk());
  }

  @Test
  void login_andWebLogin_useUpTheSameCount() throws Exception {
    String email = registerUser();
    login("203.0.113.5", email, PASSWORD).andExpect(status().isOk());
    webLogin("203.0.113.5", email, PASSWORD).andExpect(status().isOk());
    login("203.0.113.5", email, PASSWORD).andExpect(status().isOk());

    assertTooManyRequests(webLogin("203.0.113.5", email, PASSWORD));
  }

  @Test
  void refresh_isNeverRefused_fromAnAddressRefusedAtLogin() throws Exception {
    String email = registerUser();
    TokenBody token = readBody(login("203.0.113.6", email, PASSWORD).andExpect(status().isOk()), TokenBody.class);
    login("203.0.113.6", email, PASSWORD).andExpect(status().isOk());
    login("203.0.113.6", email, PASSWORD).andExpect(status().isOk());
    login("203.0.113.6", email, PASSWORD).andExpect(status().isTooManyRequests());

    mockMvc.perform(
        from("203.0.113.6", post(REFRESH_URL)).content(refreshTokenJson(token.refreshToken()))
    ).andExpect(status().isOk());
  }

  @Test
  void login_fromOneIpv6Slash64_sharesOneCount_andAnotherSlash64HasItsOwn() throws Exception {
    String email = registerUser();
    login("2001:db8:0:1::1", email, PASSWORD).andExpect(status().isOk());
    login("2001:db8:0:1::2", email, PASSWORD).andExpect(status().isOk());
    login("2001:db8:0:1:ffff:ffff:ffff:ffff", email, PASSWORD).andExpect(status().isOk());

    assertTooManyRequests(login("2001:db8:0:1::3", email, PASSWORD));
    login("2001:db8:0:2::1", email, PASSWORD).andExpect(status().isOk());
  }
}
