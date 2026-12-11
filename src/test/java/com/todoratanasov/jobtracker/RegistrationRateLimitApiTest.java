package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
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

  private ResultActions register(String address, String email) throws Exception {
    return mockMvc.perform(from(address, post(REGISTER_URL)).content(credentials(email, PASSWORD)));
  }

  private ResultActions login(String address, String email) throws Exception {
    return mockMvc.perform(from(address, post(LOGIN_URL)).content(credentials(email, PASSWORD)));
  }

  private static String newEmail() {
    return UUID.randomUUID() + "@example.com";
  }

  @Test
  void register_fourthFromOneAddress_returns429WithRetryAfter_theSameAsLogin() throws Exception {
    String email = newEmail();
    register("203.0.113.1", email).andExpect(status().isCreated());
    register("203.0.113.1", newEmail()).andExpect(status().isCreated());
    register("203.0.113.1", newEmail()).andExpect(status().isCreated());
    for (int i = 0; i < 3; i++) {
      login("203.0.113.2", email).andExpect(status().isOk());
    }
    MvcResult loginRefused = login("203.0.113.2", email).andExpect(status().isTooManyRequests()).andReturn();

    MvcResult registerRefused = register("203.0.113.1", newEmail())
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
    register("203.0.113.3", email).andExpect(status().isCreated());
    register("203.0.113.3", email).andExpect(status().isConflict());
    register("203.0.113.3", email).andExpect(status().isConflict());

    register("203.0.113.3", newEmail()).andExpect(status().isTooManyRequests());
  }

  @Test
  void registering_doesNotUseUpTheLoginCount() throws Exception {
    String email = newEmail();
    register("203.0.113.4", email).andExpect(status().isCreated());
    register("203.0.113.4", newEmail()).andExpect(status().isCreated());
    register("203.0.113.4", newEmail()).andExpect(status().isCreated());

    for (int i = 0; i < 3; i++) {
      login("203.0.113.4", email).andExpect(status().isOk());
    }
  }

  @Test
  void loggingIn_doesNotUseUpTheRegistrationCount() throws Exception {
    String email = newEmail();
    register("203.0.113.5", email).andExpect(status().isCreated());
    for (int i = 0; i < 3; i++) {
      login("203.0.113.6", email).andExpect(status().isOk());
    }

    for (int i = 0; i < 3; i++) {
      register("203.0.113.6", newEmail()).andExpect(status().isCreated());
    }
  }
}
