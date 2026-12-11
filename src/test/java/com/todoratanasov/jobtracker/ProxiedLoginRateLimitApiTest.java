package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

// A real server, because only Tomcat reads X-Forwarded-For; MockMvc never does. HttpClient connects from loopback,
// which Tomcat trusts as a proxy, so it plays the reverse proxy here. An hour's period, so no token refills while a
// test runs; each test sends for its own client addresses, since the tests share the buckets.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "app.rate-limit.login.requests=3",
      "app.rate-limit.login.period=PT1H"
    }
)
class ProxiedLoginRateLimitApiTest extends AbstractIntegrationTest {

  private static final String X_FORWARDED_FOR = "X-Forwarded-For";

  @LocalServerPort
  private int port;

  private final ResponseMatchesDocs responseMatchesDocs;
  private final HttpClient httpClient = HttpClient.newHttpClient();

  @Autowired
  ProxiedLoginRateLimitApiTest(ResponseMatchesDocs responseMatchesDocs) {
    this.responseMatchesDocs = responseMatchesDocs;
  }

  /** Logs in through the proxy, which passes this X-Forwarded-For on, and returns the status. */
  private int loginForwardedFor(String forwardedFor, String email) throws Exception {
    HttpResponse<String> response = httpClient.send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + LOGIN_URL))
            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .header(X_FORWARDED_FOR, forwardedFor)
            .POST(HttpRequest.BodyPublishers.ofString(credentials(email, PASSWORD)))
            .build(),
        HttpResponse.BodyHandlers.ofString()
    );
    responseMatchesDocs.checkRealServerResponse("POST", LOGIN_URL, response.statusCode(), response.body());
    return response.statusCode();
  }

  @Test
  void login_forTwoClientsBehindOneProxy_countsEachSeparately() throws Exception {
    String email = registerUser();
    for (int i = 0; i < 3; i++) {
      assertThat(loginForwardedFor("203.0.113.11", email)).isEqualTo(200);
    }

    assertThat(loginForwardedFor("203.0.113.11", email)).isEqualTo(429);
    assertThat(loginForwardedFor("203.0.113.12", email)).isEqualTo(200);
  }

  // The proxy appends the address it saw to whatever X-Forwarded-For the client sent, so Tomcat takes the rightmost
  // entry that isn't itself a trusted proxy. The last login shows the count is the client's, not the proxy's.
  @Test
  void login_withAddressesTheClientPrepends_getsNoFreshCount() throws Exception {
    String email = registerUser();
    for (int i = 1; i <= 3; i++) {
      assertThat(loginForwardedFor("198.51.100." + i + ", 203.0.113.13", email)).isEqualTo(200);
    }

    assertThat(loginForwardedFor("198.51.100.4, 203.0.113.13", email)).isEqualTo(429);
    assertThat(loginForwardedFor("203.0.113.14", email)).isEqualTo(200);
  }
}
