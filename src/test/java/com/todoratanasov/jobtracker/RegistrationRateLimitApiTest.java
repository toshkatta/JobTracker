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

// An hour's period, so no token refills while a test runs. The tests share one context, and with it the buckets, so
// each test sends from its own addresses.
@TestPropertySource(
    properties = {
      "app.rate-limit.register.requests=3",
      "app.rate-limit.register.period=PT1H",
      "app.rate-limit.login.requests=3",
      "app.rate-limit.login.period=PT1H"
    }
)
class RegistrationRateLimitApiTest extends AbstractIntegrationTest {

  private ResultActions registerFrom(String address, String email) throws Exception {
    return mockMvc.perform(from(address, post(REGISTER_URL)).content(credentials(email, PASSWORD)));
  }

  private ResultActions loginFrom(String address, String email) throws Exception {
    return mockMvc.perform(from(address, post(LOGIN_URL)).content(credentials(email, PASSWORD)));
  }

  /** Logs in from this address until the login limit of 3 is used up. */
  private void useUpTheLoginLimit(String address, String email) throws Exception {
    for (int i = 0; i < 3; i++) {
      loginFrom(address, email).andExpect(status().isOk());
    }
  }

  @Test
  void register_fourthFromOneAddress_returns429WithRetryAfter_theSameAsLogin() throws Exception {
    String email = newEmail();
    registerFrom("203.0.113.1", email).andExpect(status().isCreated());
    registerFrom("203.0.113.1", newEmail()).andExpect(status().isCreated());
    registerFrom("203.0.113.1", newEmail()).andExpect(status().isCreated());
    useUpTheLoginLimit("203.0.113.2", email);
    MvcResult loginRefused = loginFrom("203.0.113.2", email).andExpect(status().isTooManyRequests()).andReturn();

    MvcResult registerRefused = registerFrom("203.0.113.1", newEmail())
        .andExpect(status().isTooManyRequests())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andReturn();

    assertThat(readBody(registerRefused, ErrorBody.class)).isEqualTo(readBody(loginRefused, ErrorBody.class));
    assertThat(Long.parseLong(registerRefused.getResponse().getHeader(HttpHeaders.RETRY_AFTER)))
        .isBetween(1L, 3600L);
  }

  @Test
  void register_takenEmailsCountTowardTheLimit() throws Exception {
    String email = newEmail();
    registerFrom("203.0.113.3", email).andExpect(status().isCreated());
    registerFrom("203.0.113.3", email).andExpect(status().isConflict());
    registerFrom("203.0.113.3", email).andExpect(status().isConflict());

    registerFrom("203.0.113.3", newEmail()).andExpect(status().isTooManyRequests());
  }

  @Test
  void register_doesNotUseUpTheLoginCount() throws Exception {
    String email = newEmail();
    registerFrom("203.0.113.4", email).andExpect(status().isCreated());
    registerFrom("203.0.113.4", newEmail()).andExpect(status().isCreated());
    registerFrom("203.0.113.4", newEmail()).andExpect(status().isCreated());

    useUpTheLoginLimit("203.0.113.4", email);
  }

  @Test
  void login_doesNotUseUpTheRegistrationCount() throws Exception {
    String email = newEmail();
    registerFrom("203.0.113.5", email).andExpect(status().isCreated());
    useUpTheLoginLimit("203.0.113.6", email);

    for (int i = 0; i < 3; i++) {
      registerFrom("203.0.113.6", newEmail()).andExpect(status().isCreated());
    }
  }
}
