package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

public class JobApplicationApiTest extends AbstractIntegrationTest {

  private static final String JOB_APPLICATIONS_URL = ApiPaths.API_PREFIX + ApiPaths.JOB_APPLICATIONS;
  private static final String JOB_APPLICATION_URL = JOB_APPLICATIONS_URL + "/{id}";
  private static final UUID MISSING_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

  private JobApplicationClient jobApplications;

  record PageBody(List<JobApplicationBody> content, PageInfo page) {
  }

  record PageInfo(int size, int number, long totalElements, int totalPages) {
  }

  @BeforeEach
  void setUp() {
    jobApplications = new JobApplicationClient(mockMvc, jsonMapper);
  }

  @Test
  void create_returnsTheCreatedJobApplication_andItCanBeFetched() throws Exception {
    TestUser user = registerAndLogin();

    var created = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"company":"Acme","position":"Backend Dev","status":"APPLIED","salary":5000}""")
        )
            .andExpect(status().isCreated())
            .andExpect(header().exists(HttpHeaders.LOCATION)),
        JobApplicationBody.class
    );

    assertThat(created.id()).isNotNull();
    assertThat(created).isEqualTo(new JobApplicationBody(created.id(), "Acme", "Backend Dev", "APPLIED", 5000));

    var fetched = readBody(
        mockMvc.perform(
            get(JOB_APPLICATION_URL, created.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(fetched).isEqualTo(created);
  }

  @ParameterizedTest
  @ValueSource(strings = { "ACCEPTED", "WITHDRAWN" })
  void create_acceptsTheAcceptedAndWithdrawnStatuses(String status) throws Exception {
    TestUser user = registerAndLogin();

    JobApplicationBody created = jobApplications.create(user, "Acme", status);

    assertThat(created).isEqualTo(new JobApplicationBody(created.id(), "Acme", "Dev", status, 5000));
  }

  @Test
  void anotherUsersJobApplication_looksLikeItDoesNotExist() throws Exception {
    TestUser owner = registerAndLogin();
    TestUser intruder = registerAndLogin();
    JobApplicationBody acme = jobApplications.create(owner, "Acme");
    String intruderAuth = intruder.authorization();

    ErrorBody intruderError = readBody(
        mockMvc.perform(get(JOB_APPLICATION_URL, acme.id()).header(HttpHeaders.AUTHORIZATION, intruderAuth))
            .andExpect(status().isNotFound()),
        ErrorBody.class
    );
    ErrorBody missingError = readBody(
        mockMvc.perform(get(JOB_APPLICATION_URL, MISSING_ID).header(HttpHeaders.AUTHORIZATION, intruderAuth))
            .andExpect(status().isNotFound()),
        ErrorBody.class
    );
    assertThat(intruderError.title()).isEqualTo(missingError.title());

    mockMvc.perform(delete(JOB_APPLICATION_URL, acme.id()).header(HttpHeaders.AUTHORIZATION, intruderAuth))
        .andExpect(status().isNotFound());

    mockMvc.perform(
        put(JOB_APPLICATION_URL, acme.id())
            .header(HttpHeaders.AUTHORIZATION, intruderAuth)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"company": "Hacked", "position": "Hacker", "status": "OFFER", "salary": 6000}""")
    )
        .andExpect(status().isNotFound());

    // and the owner's job application is untouched
    var ownerJobApplication = readBody(
        mockMvc.perform(
            get(JOB_APPLICATION_URL, acme.id()).header(
                HttpHeaders.AUTHORIZATION, owner.authorization()
            )
        )
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );
    assertThat(ownerJobApplication).isEqualTo(acme);
  }

  @Test
  void list_returnsOnlyTheCallersJobApplications() throws Exception {
    TestUser schwarzGruppe = registerAndLogin();
    TestUser metroAG = registerAndLogin();
    JobApplicationBody kaufland = jobApplications.create(schwarzGruppe, "Kaufland");
    JobApplicationBody lidl = jobApplications.create(schwarzGruppe, "Lidl");
    JobApplicationBody metro = jobApplications.create(metroAG, "Metro");

    PageBody schwarzGruppePage = readBody(
        mockMvc.perform(
            get(JOB_APPLICATIONS_URL).header(
                HttpHeaders.AUTHORIZATION, schwarzGruppe.authorization()
            )
        )
            .andExpect(status().isOk()),
        PageBody.class
    );
    PageBody metroAGPage = readBody(
        mockMvc.perform(
            get(JOB_APPLICATIONS_URL).header(
                HttpHeaders.AUTHORIZATION, metroAG.authorization()
            )
        )
            .andExpect(status().isOk()),
        PageBody.class
    );

    assertThat(schwarzGruppePage.content()).containsExactlyInAnyOrder(kaufland, lidl);
    assertThat(schwarzGruppePage.page().totalElements()).isEqualTo(2);
    assertThat(metroAGPage.content()).containsExactly(metro);
    assertThat(metroAGPage.page().totalElements()).isEqualTo(1);
  }

  @Test
  void list_filteredByAcceptedOrWithdrawn_returnsOnlyTheCallersJobApplicationsWithThatStatus() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    jobApplications.create(user, "Kaufland", "APPLIED");
    JobApplicationBody lidl = jobApplications.create(user, "Lidl", "ACCEPTED");
    JobApplicationBody metro = jobApplications.create(user, "Metro", "WITHDRAWN");
    jobApplications.create(otherUser, "Billa", "ACCEPTED");
    jobApplications.create(otherUser, "Penny", "WITHDRAWN");

    PageBody accepted = readBody(
        mockMvc.perform(
            get(JOB_APPLICATIONS_URL)
                .param("status", "ACCEPTED")
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isOk()),
        PageBody.class
    );
    PageBody withdrawn = readBody(
        mockMvc.perform(
            get(JOB_APPLICATIONS_URL)
                .param("status", "WITHDRAWN")
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isOk()),
        PageBody.class
    );

    assertThat(accepted.content()).containsExactly(lidl);
    assertThat(withdrawn.content()).containsExactly(metro);
  }

  @ParameterizedTest
  @CsvSource({ "REJECTED, APPLIED", "OFFER, ACCEPTED", "OFFER, WITHDRAWN" })
  void update_changesTheStatusToAnyOther(String from, String to) throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody original = jobApplications.create(user, "Acme", from);

    var updated = readBody(
        mockMvc.perform(
            put(JOB_APPLICATION_URL, original.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"company":"Acme","position":"Dev","status":"%s","salary":5000}""".formatted(to))
        )
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(updated).isEqualTo(new JobApplicationBody(original.id(), "Acme", "Dev", to, 5000));
  }

  @Test
  void create_withEmptyBody_returns400_listingEveryRequiredField() throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
        )
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactlyInAnyOrder("company", "position", "status");
  }

  @Test
  void delete_missingJobApplication_returns404() throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        mockMvc.perform(
            delete(JOB_APPLICATION_URL, MISSING_ID)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isNotFound()),
        ErrorBody.class
    );

    assertThat(error.title()).isEqualTo("Job application not found");
  }

  @Test
  void list_withUnknownSortField_returns400() throws Exception {
    TestUser user = registerAndLogin();

    mockMvc.perform(
        get(JOB_APPLICATIONS_URL)
            .param("sort", "nonsense")
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
    )
        .andExpect(status().isBadRequest());
  }
}
