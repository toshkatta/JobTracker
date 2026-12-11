package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

public class AuthApiTest extends AbstractIntegrationTest {

  private MvcResult refreshAfter(CountDownLatch start, String refreshToken) throws Exception {
    start.await();
    return postRefresh(refreshToken).andReturn();
  }

  private ResultActions postLogout(String refreshToken) throws Exception {
    return mockMvc.perform(
        post(LOGOUT_URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "%s"}""".formatted(refreshToken))
    );
  }

  private ResultActions postRegister(String email, String password) throws Exception {
    return mockMvc.perform(
        post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(credentials(email, password))
    );
  }

  private ResultActions postLogin(String email, String password) throws Exception {
    return mockMvc.perform(
        post(LOGIN_URL).contentType(MediaType.APPLICATION_JSON).content(credentials(email, password))
    );
  }

  private void assertRejectsThePassword(ResultActions result) throws Exception {
    ErrorBody error = readBody(result.andExpect(status().isBadRequest()), ErrorBody.class);
    assertThat(error.errors()).extracting(FieldErrorBody::field).containsExactly("password");
  }

  @Test
  void register_withAPasswordOver72Bytes_registersAndLogsIn() throws Exception {
    String email = UUID.randomUUID() + "@example.com";
    String password = "é".repeat(37);

    postRegister(email, password).andExpect(status().isCreated());
    postLogin(email, password).andExpect(status().isOk());
  }

  @Test
  void register_countsThePasswordInCodePoints_upTo128() throws Exception {
    postRegister(UUID.randomUUID() + "@example.com", "😀".repeat(128)).andExpect(status().isCreated());
    assertRejectsThePassword(postRegister(UUID.randomUUID() + "@example.com", "😀".repeat(129)));
  }

  @Test
  void register_countsThePasswordInCodePoints_from8() throws Exception {
    postRegister(UUID.randomUUID() + "@example.com", "😀".repeat(8)).andExpect(status().isCreated());
    assertRejectsThePassword(postRegister(UUID.randomUUID() + "@example.com", "😀".repeat(7)));
  }

  // 128 decomposed "é" are 256 code points as sent and 128 after NFC
  @Test
  void register_countsThePasswordAfterNfcNormalization() throws Exception {
    postRegister(UUID.randomUUID() + "@example.com", "e\u0301".repeat(128)).andExpect(status().isCreated());
  }

  @Test
  void login_matchesADecomposedPassword_typedPrecomposed() throws Exception {
    String email = UUID.randomUUID() + "@example.com";

    postRegister(email, "Cafe\u0301-qwe-123").andExpect(status().isCreated());
    postLogin(email, "Caf\u00e9-qwe-123").andExpect(status().isOk());
  }

  @Test
  void login_verifiesTheWholePassword() throws Exception {
    String email = UUID.randomUUID() + "@example.com";
    String password = "a".repeat(127);

    postRegister(email, password + "b").andExpect(status().isCreated());
    postLogin(email, password + "c").andExpect(status().isUnauthorized());
  }

  @Test
  void register_withDuplicateEmail_returns409() throws Exception {
    String body = credentials(UUID.randomUUID() + "@example.com", PASSWORD);

    mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated());

    mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isConflict());
  }

  @Test
  void register_withDuplicateNormalizedEmail_returns409() throws Exception {
    String email = UUID.randomUUID() + "@example.com";
    String lowercaseEmailBody = credentials(email, PASSWORD);
    String uppercaseEmailBody = credentials(email.toUpperCase(Locale.ROOT), PASSWORD);

    mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(lowercaseEmailBody))
        .andExpect(status().isCreated());

    mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(uppercaseEmailBody))
        .andExpect(status().isConflict());
  }

  @Test
  void register_withInvalidEmailAndShortPassword_returns400AndListsEmailAndPassword() throws Exception {
    String body = credentials("not-an-email", "abc123");

    ErrorBody error = readBody(
        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactlyInAnyOrder("email", "password");
  }

  @Test
  void login_withAPlainTextBody_returns415_namingTheTypesItReads() throws Exception {
    ErrorBody error = readBody(
        mockMvc.perform(post(LOGIN_URL).contentType(MediaType.TEXT_PLAIN).content("not json"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(HttpHeaders.ACCEPT, containsString("application/json"))),
        ErrorBody.class
    );

    assertThat(error.title()).isEqualTo("Unsupported Media Type");
  }

  // The API speaks JSON only; YAML support would come from springdoc's YAML dependency, not from a choice
  @Test
  void login_withAYamlBody_returns415() throws Exception {
    TestUser user = registerAndLogin();

    mockMvc.perform(
        post(LOGIN_URL)
            .contentType("application/yaml")
            .content("email: " + user.email() + "\npassword: " + PASSWORD + "\n")
    ).andExpect(status().isUnsupportedMediaType());
  }

  @Test
  void login_failsIdentically_forWrongPasswordAndUnknownEmail() throws Exception {
    TestUser user = registerAndLogin();

    String wrongPassword = mockMvc.perform(
        post(LOGIN_URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content(credentials(user.email(), "completely-wrong-password"))
    )
        .andExpect(status().isUnauthorized())
        .andReturn().getResponse().getContentAsString();

    String unknownEmail = mockMvc.perform(
        post(LOGIN_URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content(credentials(UUID.randomUUID() + "@example.com", "completely-wrong-password"))
    )
        .andExpect(status().isUnauthorized())
        .andReturn().getResponse().getContentAsString();

    assertThat(wrongPassword).isEqualTo(unknownEmail);
  }

  @Test
  void refresh_returnsNewTokens_andTheNewAccessTokenWorks() throws Exception {
    TestUser user = registerAndLogin();

    TokenBody renewed = readBody(postRefresh(user.refreshToken()).andExpect(status().isOk()), TokenBody.class);

    assertThat(renewed.refreshToken()).isNotBlank().isNotEqualTo(user.refreshToken());
    mockMvc.perform(
        get(JobApplicationClient.URL)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + renewed.accessToken())
    )
        .andExpect(status().isOk());
  }

  @Test
  void refresh_withAnAlreadyUsedToken_returns401() throws Exception {
    TestUser user = registerAndLogin();

    postRefresh(user.refreshToken()).andExpect(status().isOk());
    postRefresh(user.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_reuseOfAnOldToken_revokesTheWholeFamily() throws Exception {
    TestUser user = registerAndLogin();
    TokenBody second = readBody(postRefresh(user.refreshToken()).andExpect(status().isOk()), TokenBody.class);

    postRefresh(user.refreshToken()).andExpect(status().isUnauthorized());
    postRefresh(second.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_sameTokenTwiceConcurrently_onlyOneSucceeds_andTheFamilyIsRevoked() throws Exception {
    TestUser user = registerAndLogin();
    CountDownLatch start = new CountDownLatch(1);

    List<MvcResult> results;
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      List<Future<MvcResult>> futures = List.of(
          executor.submit(() -> refreshAfter(start, user.refreshToken())),
          executor.submit(() -> refreshAfter(start, user.refreshToken()))
      );
      start.countDown();
      results = List.of(futures.get(0).get(), futures.get(1).get());
    }

    assertThat(results)
        .extracting(result -> result.getResponse().getStatus())
        .containsExactlyInAnyOrder(200, 401);

    MvcResult winner = results.stream().filter(result -> result.getResponse().getStatus() == 200).findFirst()
        .orElseThrow();
    TokenBody winnerTokens = readBody(winner, TokenBody.class);
    postRefresh(winnerTokens.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_withUnknownToken_returns401() throws Exception {
    postRefresh("unknown-token").andExpect(status().isUnauthorized());
  }

  @Test
  void logout_revokesTheRefreshToken() throws Exception {
    TestUser user = registerAndLogin();

    postLogout(user.refreshToken()).andExpect(status().isNoContent());
    postRefresh(user.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void logout_withUnknownToken_stillReturns204() throws Exception {
    postLogout("unknown-token").andExpect(status().isNoContent());
  }

  @Test
  void refresh_withBlankToken_returns400() throws Exception {
    postRefresh("").andExpect(status().isBadRequest());
  }
}
