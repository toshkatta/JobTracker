package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

public class UserApiTest extends AbstractIntegrationTest {

  private static final String ME_URL = "/api/users/me";

  private ResultActions getMe(TestUser user) throws Exception {
    return mockMvc.perform(get(ME_URL).header(HttpHeaders.AUTHORIZATION, user.authorization()));
  }

  @Test
  void me_withValidToken_returnsTheCallersIdAndLowercasedEmail() throws Exception {
    String localPart = UUID.randomUUID().toString();
    TestUser user = registerAndLogin(localPart.toUpperCase(Locale.ROOT) + "@Example.COM");

    UserBody me = readBody(getMe(user).andExpect(status().isOk()), UserBody.class);

    assertThat(me).isEqualTo(new UserBody(user.id(), localPart + "@example.com"));
  }

  @Test
  void me_returnsOnlyTheCaller_forEachOfTwoUsers() throws Exception {
    TestUser alice = registerAndLogin();
    TestUser bob = registerAndLogin();

    UserBody aliceMe = readBody(getMe(alice).andExpect(status().isOk()), UserBody.class);
    UserBody bobMe = readBody(getMe(bob).andExpect(status().isOk()), UserBody.class);

    assertThat(aliceMe).isEqualTo(new UserBody(alice.id(), alice.email()));
    assertThat(bobMe).isEqualTo(new UserBody(bob.id(), bob.email()));
  }

  @Test
  void me_askingForYaml_returns406_offeringOnlyJson() throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        mockMvc.perform(
            get(ME_URL).header(HttpHeaders.AUTHORIZATION, user.authorization()).accept("application/yaml")
        )
            .andExpect(status().isNotAcceptable())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)),
        ErrorBody.class
    );

    assertThat(error.title()).isEqualTo("Not Acceptable");
    assertThat(error.detail()).contains("application/json").doesNotContain("yaml");
  }

  @Test
  void me_withoutToken_returns401() throws Exception {
    mockMvc.perform(get(ME_URL)).andExpect(status().isUnauthorized());
  }

  @Test
  void me_withTamperedToken_returns401() throws Exception {
    TestUser user = registerAndLogin();

    mockMvc.perform(get(ME_URL).header(HttpHeaders.AUTHORIZATION, user.authorization() + "x"))
        .andExpect(status().isUnauthorized());
  }
}
