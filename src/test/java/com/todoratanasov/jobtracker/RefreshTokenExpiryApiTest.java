package com.todoratanasov.jobtracker;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

// A zero refresh TTL makes every refresh token expired the moment it is issued.
@TestPropertySource(properties = "app.jwt.refresh-ttl=PT0S")
class RefreshTokenExpiryApiTest extends AbstractIntegrationTest {

  @Test
  void refresh_withExpiredToken_returns401() throws Exception {
    TestUser user = registerAndLogin();

    postRefresh(user.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void webRefresh_withExpiredCookie_returns401_andClearsTheCookie() throws Exception {
    assertClearsTheRefreshCookie(postWebRefresh(webLoginCookie()).andExpect(status().isUnauthorized()));
  }
}
