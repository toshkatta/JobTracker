package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

public class JobApplicationApiTest extends AbstractIntegrationTest {

  private static final String JOB_APPLICATIONS_URL = ApiPaths.API_PREFIX + ApiPaths.JOB_APPLICATIONS;
  private static final String JOB_APPLICATION_URL = JOB_APPLICATIONS_URL + "/{id}";
  private static final UUID MISSING_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

  private final EntityManagerFactory entityManagerFactory;
  private JobApplicationClient jobApplications;

  record PageBody(List<JobApplicationBody> content, PageInfo page) {
  }

  record PageInfo(int size, int number, long totalElements, int totalPages) {
  }

  @Autowired
  JobApplicationApiTest(EntityManagerFactory entityManagerFactory) {
    this.entityManagerFactory = entityManagerFactory;
  }

  @BeforeEach
  void setUp() {
    jobApplications = new JobApplicationClient(mockMvc, jsonMapper);
  }

  private PageBody listJobApplications(TestUser user, String query) throws Exception {
    return readBody(
        mockMvc.perform(get(JOB_APPLICATIONS_URL + query).header(HttpHeaders.AUTHORIZATION, user.authorization()))
            .andExpect(status().isOk()),
        PageBody.class
    );
  }

  private ResultActions postJobApplicationWith(TestUser user, String field, String text) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>(
        Map.of("company", "Acme", "position", "Dev", "status", "APPLIED", "appliedOn", "2026-11-20T09:30:00Z")
    );
    body.put(field, text);

    return mockMvc.perform(
        post(JOB_APPLICATIONS_URL)
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
            .contentType(MediaType.APPLICATION_JSON)
            .content(jsonMapper.writeValueAsString(body))
    );
  }

  /** Lists with the given query parameters, name then value, sent as they are: MockMvc encodes them. */
  private ResultActions listJobApplicationsWith(TestUser user, String... namesAndValues) throws Exception {
    var request = get(JOB_APPLICATIONS_URL).header(HttpHeaders.AUTHORIZATION, user.authorization());
    for (int i = 0; i < namesAndValues.length; i += 2) {
      request.queryParam(namesAndValues[i], namesAndValues[i + 1]);
    }
    return mockMvc.perform(request);
  }

  private PageBody listJobApplications(TestUser user, String... namesAndValues) throws Exception {
    return readBody(listJobApplicationsWith(user, namesAndValues).andExpect(status().isOk()), PageBody.class);
  }

  /** How many database queries listing a full page of this size takes. */
  private long queriesToList(TestUser user, int size) throws Exception {
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.setStatisticsEnabled(true);
    try {
      statistics.clear();
      assertThat(listJobApplications(user, "size", String.valueOf(size)).content()).hasSize(size);
      return statistics.getPrepareStatementCount();
    } finally {
      statistics.setStatisticsEnabled(false);
    }
  }

  private JobApplicationBody createWithCompanyAndPosition(TestUser user, String company, String position)
      throws Exception {
    Map<String, Object> body = Map.of(
        "company",
        company,
        "position",
        position,
        "status",
        "APPLIED",
        "appliedOn",
        "2026-11-20T09:30:00Z"
    );
    return readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body))
        )
            .andExpect(status().isCreated()),
        JobApplicationBody.class
    );
  }

  /** Salary may be null: a job application without one. */
  private JobApplicationBody createWithSalary(TestUser user, String company, Integer salary) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>(
        Map.of("company", company, "position", "Dev", "status", "APPLIED", "appliedOn", "2026-11-20T09:30:00Z")
    );
    body.put("salary", salary);
    return readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body))
        )
            .andExpect(status().isCreated()),
        JobApplicationBody.class
    );
  }

  /** A job application with a salary and one note, for the test that combines every filter. */
  private JobApplicationBody createWithNote(
      TestUser user,
      String company,
      String status,
      int salary,
      String appliedOn,
      boolean important
  ) throws Exception {
    Map<String, Object> body = Map.of(
        "company",
        company,
        "position",
        "Dev",
        "status",
        status,
        "salary",
        salary,
        "appliedOn",
        appliedOn
    );
    JobApplicationBody created = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body))
        )
            .andExpect(status().isCreated()),
        JobApplicationBody.class
    );
    createNote(user, created.id(), "Follow up", important);
    return created.withHasImportantNote(important);
  }

  private static String[] append(String[] namesAndValues, String... more) {
    String[] all = Arrays.copyOf(namesAndValues, namesAndValues.length + more.length);
    System.arraycopy(more, 0, all, namesAndValues.length, more.length);
    return all;
  }

  @Test
  void create_returnsTheCreatedJobApplication_andItCanBeFetched() throws Exception {
    TestUser user = registerAndLogin();
    Instant beforeCreate = Instant.now().truncatedTo(ChronoUnit.MICROS);

    var created = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"company":"Acme","position":"Backend Dev","status":"APPLIED","salary":5000,
                    "appliedOn":"2026-11-20T09:30:00Z"}""")
        )
            .andExpect(status().isCreated())
            .andExpect(header().exists(HttpHeaders.LOCATION)),
        JobApplicationBody.class
    );

    assertThat(created.id()).isNotNull();
    assertThat(created.createdAt()).isAfterOrEqualTo(beforeCreate);
    assertThat(created.updatedAt()).isAfterOrEqualTo(created.createdAt());
    assertThat(created).isEqualTo(
        new JobApplicationBody(
            created.id(),
            "Acme",
            "Backend Dev",
            "APPLIED",
            5000,
            "2026-11-20T09:30:00Z",
            created.createdAt(),
            created.updatedAt(),
            false
        )
    );

    var fetched = jobApplications.fetch(user, created.id());

    assertThat(fetched).isEqualTo(created);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "ACCEPTED",
        "WITHDRAWN"
      }
  )
  void create_acceptsTheAcceptedAndWithdrawnStatuses(String status) throws Exception {
    TestUser user = registerAndLogin();

    JobApplicationBody created = jobApplications.create(user, "Acme", status);

    assertThat(created)
        .isEqualTo(
            new JobApplicationBody(
                created.id(), "Acme", "Dev", status, 5000, "2026-11-02T09:30:00Z", created.createdAt(),
                created.updatedAt(), false
            )
        );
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
                {"company": "Hacked", "position": "Hacker", "status": "OFFER", "salary": 6000,
                "appliedOn": "2026-11-20T09:30:00Z"}""")
    )
        .andExpect(status().isNotFound());

    // and the owner's job application is untouched
    var ownerJobApplication = jobApplications.fetch(owner, acme.id());
    assertThat(ownerJobApplication).isEqualTo(acme);
  }

  @Test
  void list_returnsOnlyTheCallersJobApplications() throws Exception {
    TestUser schwarzGruppe = registerAndLogin();
    TestUser metroAG = registerAndLogin();
    JobApplicationBody kaufland = jobApplications.create(schwarzGruppe, "Kaufland");
    JobApplicationBody lidl = jobApplications.create(schwarzGruppe, "Lidl");
    JobApplicationBody metro = jobApplications.create(metroAG, "Metro");

    PageBody schwarzGruppePage = listJobApplications(schwarzGruppe, "");
    PageBody metroAGPage = listJobApplications(metroAG, "");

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

    PageBody accepted = listJobApplications(user, "?status=ACCEPTED");
    PageBody withdrawn = listJobApplications(user, "?status=WITHDRAWN");

    assertThat(accepted.content()).containsExactly(lidl);
    assertThat(withdrawn.content()).containsExactly(metro);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "?status=INTERVIEW&status=OFFER",
        "?status=INTERVIEW,OFFER"
      }
  )
  void list_filteredBySeveralStatuses_returnsTheCallersJobApplicationsAtAnyOfThem(String query) throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    jobApplications.create(user, "Kaufland", "APPLIED");
    JobApplicationBody lidl = jobApplications.create(user, "Lidl", "INTERVIEW");
    JobApplicationBody metro = jobApplications.create(user, "Metro", "OFFER");
    jobApplications.create(otherUser, "Billa", "INTERVIEW");
    jobApplications.create(otherUser, "Penny", "OFFER");

    PageBody page = listJobApplications(user, query);

    assertThat(page.content()).containsExactlyInAnyOrder(lidl, metro);
    assertThat(page.page().totalElements()).isEqualTo(2);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "?status=INTERVIEW&status=INTERVIEW",
        "?status=INTERVIEW,INTERVIEW"
      }
  )
  void list_filteredByTheSameStatusTwice_returnsWhatItDoesForItOnce(String query) throws Exception {
    TestUser user = registerAndLogin();
    jobApplications.create(user, "Kaufland", "APPLIED");
    JobApplicationBody lidl = jobApplications.create(user, "Lidl", "INTERVIEW");

    PageBody page = listJobApplications(user, query);

    assertThat(page.content()).containsExactly(lidl);
    assertThat(page.page().totalElements()).isEqualTo(1);
  }

  @Test
  void list_withAnEmptyStatus_isNotFiltered() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody kaufland = jobApplications.create(user, "Kaufland", "APPLIED");
    JobApplicationBody lidl = jobApplications.create(user, "Lidl", "INTERVIEW");

    assertThat(listJobApplications(user, "?status=").content()).containsExactlyInAnyOrder(kaufland, lidl);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "?status=NOPE                   | NOPE",
        "?status=INTERVIEW,NOPE         | INTERVIEW,NOPE",
        "?status=INTERVIEW&status=NOPE  | INTERVIEW,NOPE"
      }
  )
  void list_filteredByAnUnknownStatus_returns400NamingStatus(String query, String rejected) throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        mockMvc.perform(get(JOB_APPLICATIONS_URL + query).header(HttpHeaders.AUTHORIZATION, user.authorization()))
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody("Bad Request", "Failed to convert 'status' with value: '" + rejected + "'", null)
    );
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "company",
        "position"
      }
  )
  void list_filteredByText_returnsTheCallersJobApplicationsContainingItInAnyCase(String field) throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    JobApplicationBody match = createWithCompanyAndPosition(user, "Deutsche Bank AG", "Investment Banking Analyst");
    createWithCompanyAndPosition(user, "Kaufland", "Cashier");
    createWithCompanyAndPosition(otherUser, "Deutsche Bank AG", "Investment Banking Analyst");

    PageBody page = listJobApplications(user, field, "bAnK");

    assertThat(page.content()).containsExactly(match);
    assertThat(page.page().totalElements()).isEqualTo(1);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "100% Bio | 100 Bio  | 100%",
        "A_B      | AxB      | A_B",
        "C\\D    | CD       | C\\D",
        "C\\%D   | C%D      | C\\%"
      }
  )
  void list_filteredByText_matchesWildcardsAndTheEscapeCharacterLiterally(String match, String other, String text)
      throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody matching = createWithCompanyAndPosition(user, match, "Dev");
    createWithCompanyAndPosition(user, other, "Dev");

    assertThat(listJobApplications(user, "company", text).content()).containsExactly(matching);
  }

  @Test
  void list_filteredByText_ignoresTheCaseOfAnAccentedLetter_butDoesNotMatchItWithItsPlainOne() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody zurich = jobApplications.create(user, "Zürich Versicherung");

    assertThat(listJobApplications(user, "company", "ZÜRICH").content()).containsExactly(zurich);
    assertThat(listJobApplications(user, "company", "zurich").content()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "company",
        "position",
        "q"
      }
  )
  void list_filteredByWhitespaceOnly_isNotFiltered_andSurroundingWhitespaceIsTrimmed(String parameter)
      throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody bank = createWithCompanyAndPosition(user, "Bank Austria", "Bank Teller");
    JobApplicationBody lidl = createWithCompanyAndPosition(user, "Lidl", "Cashier");

    assertThat(listJobApplications(user, parameter, " \t ").content()).containsExactlyInAnyOrder(bank, lidl);
    assertThat(listJobApplications(user, parameter, "").content()).containsExactlyInAnyOrder(bank, lidl);
    assertThat(listJobApplications(user, parameter, "  bank ").content()).containsExactly(bank);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "company",
        "position",
        "q"
      }
  )
  void list_filteredByText_countsCodePointsAsSent_upTo100(String parameter) throws Exception {
    TestUser user = registerAndLogin();
    String hundredEmoji = "🚀".repeat(100);
    JobApplicationBody rockets = createWithCompanyAndPosition(user, hundredEmoji, hundredEmoji);
    createWithCompanyAndPosition(user, "Lidl", "Cashier");

    PageBody page = listJobApplications(user, parameter, hundredEmoji);
    ErrorBody error = readBody(
        listJobApplicationsWith(user, parameter, hundredEmoji + "🚀").andExpect(status().isBadRequest()),
        ErrorBody.class
    );
    ErrorBody paddedError = readBody(
        listJobApplicationsWith(user, parameter, " " + hundredEmoji).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(page.content()).containsExactly(rockets);
    assertThat(error.errors())
        .containsExactly(new FieldErrorBody(parameter, "length must be at most 100 characters"));
    assertThat(paddedError.errors())
        .containsExactly(new FieldErrorBody(parameter, "length must be at most 100 characters"));
  }

  @Test
  void list_filteredByQ_returnsTheJobApplicationsWithTheTextInCompanyOrPosition() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    JobApplicationBody inCompany = createWithCompanyAndPosition(user, "Bank Austria", "Teller");
    JobApplicationBody inPosition = createWithCompanyAndPosition(user, "Acme", "Banking Analyst");
    createWithCompanyAndPosition(user, "Lidl", "Cashier");
    createWithCompanyAndPosition(otherUser, "Bank Austria", "Teller");

    PageBody page = listJobApplications(user, "q", "BANK");

    assertThat(page.content()).containsExactlyInAnyOrder(inCompany, inPosition);
    assertThat(page.page().totalElements()).isEqualTo(2);
  }

  @Test
  void list_filteredByQAndCompany_returnsOnlyTheJobApplicationsMatchingBoth() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody both = createWithCompanyAndPosition(user, "Bank Austria", "Developer");
    createWithCompanyAndPosition(user, "Acme", "Developer");
    createWithCompanyAndPosition(user, "Bank Austria", "Teller");

    PageBody page = listJobApplications(user, "q", "dev", "company", "bank");

    assertThat(page.content()).containsExactly(both);
  }

  @Test
  void list_filteredByAppliedOnRange_includesItsStartAndExcludesItsEnd() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    jobApplications.create(user, "October", "APPLIED", "2026-10-31T23:59:59Z");
    JobApplicationBody atFrom = jobApplications.create(user, "Start", "APPLIED", "2026-11-01T00:00:00Z");
    JobApplicationBody inside = jobApplications.create(user, "Middle", "APPLIED", "2026-11-15T12:00:00Z");
    jobApplications.create(user, "AtBefore", "APPLIED", "2026-12-01T00:00:00Z");
    jobApplications.create(otherUser, "Middle", "APPLIED", "2026-11-15T12:00:00Z");

    PageBody page = listJobApplications(
        user,
        "appliedOnFrom",
        "2026-11-01T00:00:00Z",
        "appliedOnBefore",
        "2026-12-01T00:00:00Z"
    );

    assertThat(page.content()).containsExactlyInAnyOrder(atFrom, inside);
    assertThat(page.page().totalElements()).isEqualTo(2);
  }

  @Test
  void list_filteredByOneEndOfTheAppliedOnRange_leavesTheOtherOpen() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody early = jobApplications.create(user, "Early", "APPLIED", "2026-11-01T00:00:00Z");
    JobApplicationBody middle = jobApplications.create(user, "Middle", "APPLIED", "2026-11-15T12:00:00Z");
    JobApplicationBody late = jobApplications.create(user, "Late", "APPLIED", "2026-12-01T00:00:00Z");

    assertThat(listJobApplications(user, "appliedOnFrom", "2026-11-15T12:00:00Z").content())
        .containsExactlyInAnyOrder(middle, late);
    assertThat(listJobApplications(user, "appliedOnBefore", "2026-11-15T12:00:00Z").content())
        .containsExactly(early);
  }

  @Test
  void list_filteredByAppliedOnWithAnOffset_readsItAsTheSameInstant() throws Exception {
    TestUser user = registerAndLogin();
    jobApplications.create(user, "Early", "APPLIED", "2026-11-15T11:59:59Z");
    JobApplicationBody atNoon = jobApplications.create(user, "Noon", "APPLIED", "2026-11-15T12:00:00Z");

    assertThat(listJobApplications(user, "appliedOnFrom", "2026-11-15T14:00:00+02:00").content())
        .containsExactly(atNoon);
  }

  @Test
  void list_filteredByUpdatedAtRange_followsTheLastUpdate() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    JobApplicationBody edited = jobApplications.create(user, "Edited");
    JobApplicationBody untouched = jobApplications.create(user, "Untouched");
    jobApplications.create(otherUser, "Untouched");
    JobApplicationBody afterEdit = readBody(
        jobApplications.put(user, edited.id(), "Edited", "INTERVIEW", JobApplicationClient.DEFAULT_APPLIED_ON)
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );
    String untouchedAt = untouched.updatedAt().toString();
    String editedAt = afterEdit.updatedAt().toString();

    assertThat(listJobApplications(user, "updatedAtFrom", editedAt).content()).containsExactly(afterEdit);
    assertThat(listJobApplications(user, "updatedAtBefore", editedAt).content()).containsExactly(untouched);
    assertThat(listJobApplications(user, "updatedAtFrom", untouchedAt, "updatedAtBefore", editedAt).content())
        .containsExactly(untouched);
  }

  @Test
  void list_filteredByAnInstantFinerThanAMicrosecond_keepsTheRangeHalfOpen() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody atNoon = jobApplications.create(user, "Noon", "APPLIED", "2026-11-15T12:00:00Z");

    assertThat(listJobApplications(user, "appliedOnFrom", "2026-11-15T12:00:00.000000400Z").content()).isEmpty();
    assertThat(listJobApplications(user, "appliedOnBefore", "2026-11-15T12:00:00.000000400Z").content())
        .containsExactly(atNoon);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "appliedOn",
        "updatedAt"
      }
  )
  void list_filteredByAnEmptyRange_returnsNothing(String range) throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody created = jobApplications.create(user, "Acme", "APPLIED", "2026-11-15T12:00:00Z");
    String at = range.equals("appliedOn") ? "2026-11-15T12:00:00Z" : created.updatedAt().toString();

    assertThat(listJobApplications(user, range + "From", at, range + "Before", at).content()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "appliedOn",
        "updatedAt"
      }
  )
  void list_filteredByARangeEndingBeforeItStarts_returns400NamingTheRange(String range) throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, range + "From", "2026-12-01T00:00:00Z", range + "Before", "2026-11-01T00:00:00Z")
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody(
            "Validation failed",
            "Request validation failed",
            List.of(new FieldErrorBody(range + "From", "must not be after " + range + "Before"))
        )
    );
  }

  @ParameterizedTest
  @CsvSource(
    {
      "appliedOnFrom, 2026-11-01",
      "appliedOnBefore, 2026-11-01T00:00:00",
      "updatedAtFrom, yesterday",
      "updatedAtBefore, 2026-11-01",
      "appliedOnFrom, 20261101",
      "appliedOnFrom, 1764547200000",
      "appliedOnBefore, 'Tue, 1 Dec 2026 00:00:00 GMT'"
    }
  )
  void list_filteredByATimeThatIsNotAnInstantWithAnOffset_returns400NamingIt(String parameter, String value)
      throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, parameter, value).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody("Bad Request", "Failed to convert '" + parameter + "' with value: '" + value + "'", null)
    );
  }

  @Test
  void list_filteredBySalaryRange_includesBothEnds_andLeavesOutJobApplicationsWithoutASalary() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    createWithSalary(user, "Below", 3999);
    JobApplicationBody atMin = createWithSalary(user, "AtMin", 4000);
    JobApplicationBody atMax = createWithSalary(user, "AtMax", 5000);
    createWithSalary(user, "Above", 5001);
    createWithSalary(user, "None", null);
    createWithSalary(otherUser, "Inside", 4500);

    PageBody page = listJobApplications(user, "salaryMin", "4000", "salaryMax", "5000");

    assertThat(page.content()).containsExactlyInAnyOrder(atMin, atMax);
    assertThat(page.page().totalElements()).isEqualTo(2);
  }

  @Test
  void list_filteredByOneEndOfTheSalaryRange_leavesTheOtherOpen_butStillLeavesOutNoSalary() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody zero = createWithSalary(user, "Zero", 0);
    JobApplicationBody high = createWithSalary(user, "High", 9000);
    createWithSalary(user, "None", null);

    assertThat(listJobApplications(user, "salaryMin", "9000").content()).containsExactly(high);
    assertThat(listJobApplications(user, "salaryMax", "0").content()).containsExactly(zero);
  }

  @Test
  void list_withAnEmptySalaryEnd_isNotFiltered() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody paid = createWithSalary(user, "Paid", 5000);
    JobApplicationBody unpaid = createWithSalary(user, "Unpaid", null);

    assertThat(listJobApplications(user, "salaryMin", "", "salaryMax", "").content())
        .containsExactlyInAnyOrder(paid, unpaid);
  }

  @Test
  void list_filteredBySalaryRangeWithEqualEnds_returnsThatSalaryOnly() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody exact = createWithSalary(user, "Exact", 5000);
    createWithSalary(user, "Other", 5001);

    assertThat(listJobApplications(user, "salaryMin", "5000", "salaryMax", "5000").content())
        .containsExactly(exact);
  }

  @Test
  void list_filteredBySalaryMinAboveSalaryMax_returns400NamingTheRange() throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, "salaryMin", "6000", "salaryMax", "5000").andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody(
            "Validation failed",
            "Request validation failed",
            List.of(new FieldErrorBody("salaryMin", "must not be greater than salaryMax"))
        )
    );
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "salaryMin",
        "salaryMax"
      }
  )
  void list_filteredByANegativeSalary_returns400NamingIt(String parameter) throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, parameter, "-1").andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody(
            "Validation failed",
            "Request validation failed",
            List.of(new FieldErrorBody(parameter, "must be greater than or equal to 0"))
        )
    );
  }

  @ParameterizedTest
  @CsvSource(
    {
      "salaryMin, 4000.5",
      "salaryMax, lots",
      "salaryMax, 3000000000",
      "salaryMin, 0x1F",
      "salaryMin, #1F",
      "salaryMax, ' 5000'"
    }
  )
  void list_filteredBySalaryThatIsNotAPlainInt32_returns400NamingIt(String parameter, String value)
      throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, parameter, value).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody("Bad Request", "Failed to convert '" + parameter + "' with value: '" + value + "'", null)
    );
  }

  @Test
  void list_filteredByHasImportantNote_splitsTheCallersJobApplicationsByTheirNotes() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    JobApplicationBody flagged = jobApplications.create(user, "Flagged");
    JobApplicationBody unflagged = jobApplications.create(user, "Unflagged");
    JobApplicationBody noNotes = jobApplications.create(user, "NoNotes");
    createNote(user, flagged.id(), "Call back", false);
    createNote(user, flagged.id(), "Call back", true);
    createNote(user, unflagged.id(), "Call back", false);
    JobApplicationBody othersFlagged = jobApplications.create(otherUser, "Flagged");
    createNote(otherUser, othersFlagged.id(), "Call back", true);
    jobApplications.create(otherUser, "NoNotes");

    assertThat(listJobApplications(user, "hasImportantNote", "true").content())
        .containsExactly(flagged.withHasImportantNote(true));
    assertThat(listJobApplications(user, "hasImportantNote", "false").content())
        .containsExactlyInAnyOrder(unflagged, noNotes);
  }

  @Test
  void list_filteredByHasImportantNote_countsAJobApplicationWithSeveralImportantNotesOnce() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody older = jobApplications.create(user, "Older", "APPLIED", "2026-11-01T09:00:00Z");
    JobApplicationBody newer = jobApplications.create(user, "Newer", "APPLIED", "2026-11-02T09:00:00Z");
    jobApplications.create(user, "NoNotes");
    for (JobApplicationBody flagged : List.of(older, newer)) {
      createNote(user, flagged.id(), "Call back", true);
      createNote(user, flagged.id(), "Call back", true);
    }

    // A full first page, so the total comes from the count query, not from the page's own rows
    PageBody first = listJobApplications(user, "hasImportantNote", "true", "size", "1");
    PageBody second = listJobApplications(user, "hasImportantNote", "true", "size", "1", "page", "1");

    assertThat(first.content()).containsExactly(newer.withHasImportantNote(true));
    assertThat(second.content()).containsExactly(older.withHasImportantNote(true));
    assertThat(first.page()).isEqualTo(new PageInfo(1, 0, 2, 2));
  }

  @Test
  void list_filteredByHasImportantNote_followsANoteEditedToUnimportant() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody flagged = jobApplications.create(user, "Flagged");
    NoteBody note = createNote(user, flagged.id(), "Call back", true);

    editNote(user, flagged.id(), note.id(), """
        {"content": "Call back", "important": false}""")
        .andExpect(status().isOk());

    assertThat(listJobApplications(user, "hasImportantNote", "true").content()).isEmpty();
    assertThat(listJobApplications(user, "hasImportantNote", "false").content()).containsExactly(flagged);
  }

  @Test
  void hasImportantNote_isTrueWithAtLeastOneImportantNote_inTheListAndById() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody noNotes = jobApplications.create(user, "NoNotes");
    JobApplicationBody unflagged = jobApplications.create(user, "Unflagged");
    JobApplicationBody flagged = jobApplications.create(user, "Flagged");
    JobApplicationBody flaggedTwice = jobApplications.create(user, "FlaggedTwice");
    createNote(user, unflagged.id(), "Call back", false);
    createNote(user, flagged.id(), "Call back", false);
    createNote(user, flagged.id(), "Call back", true);
    createNote(user, flaggedTwice.id(), "Call back", true);
    createNote(user, flaggedTwice.id(), "Call back", true);
    List<JobApplicationBody> expected = List.of(
        flaggedTwice.withHasImportantNote(true),
        flagged.withHasImportantNote(true),
        unflagged.withHasImportantNote(false),
        noNotes.withHasImportantNote(false)
    );

    assertThat(listJobApplications(user, "").content()).containsExactlyElementsOf(expected);
    for (JobApplicationBody jobApplication : expected) {
      assertThat(jobApplications.fetch(user, jobApplication.id())).isEqualTo(jobApplication);
    }
  }

  // The number of queries is what a client feels as a slow page, and no response shows it, so Hibernate counts them.
  @Test
  void list_takesTheSameNumberOfQueriesWhateverThePagesSize() throws Exception {
    TestUser user = registerAndLogin();
    for (int i = 0; i < 6; i++) {
      JobApplicationBody created = jobApplications.create(user, "Acme" + i);
      createNote(user, created.id(), "Call back", i % 2 == 0);
    }

    // Both pages are full with more after them, so both also run the count query
    long queriesForOne = queriesToList(user, 1);
    long queriesForFive = queriesToList(user, 5);

    assertThat(queriesForOne).isPositive();
    assertThat(queriesForFive).isEqualTo(queriesForOne);
  }

  @Test
  void list_withAnEmptyHasImportantNote_isNotFiltered() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody flagged = jobApplications.create(user, "Flagged");
    JobApplicationBody noNotes = jobApplications.create(user, "NoNotes");
    createNote(user, flagged.id(), "Call back", true);

    assertThat(listJobApplications(user, "hasImportantNote", "").content())
        .containsExactlyInAnyOrder(flagged.withHasImportantNote(true), noNotes);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "yes",
        "1",
        "on",
        "TRUE",
        "maybe"
      }
  )
  void list_filteredByHasImportantNoteThatIsNotTrueOrFalse_returns400NamingIt(String value) throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, "hasImportantNote", value).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody("Bad Request", "Failed to convert 'hasImportantNote' with value: '" + value + "'", null)
    );
  }

  @Test
  void list_withSeveralFilters_combinesThemByAnd_andSortsAndPagesTheResult() throws Exception {
    TestUser user = registerAndLogin();
    TestUser otherUser = registerAndLogin();
    JobApplicationBody low = createWithNote(user, "Bank Austria", "INTERVIEW", 4000, "2026-03-01T09:00:00Z", true);
    JobApplicationBody high = createWithNote(user, "Erste Bank", "OFFER", 6000, "2026-05-01T09:00:00Z", true);
    JobApplicationBody middle = createWithNote(user, "RBI Bank", "INTERVIEW", 5000, "2026-04-01T09:00:00Z", true);
    createWithNote(user, "Bank of Ireland", "APPLIED", 5000, "2026-04-01T09:00:00Z", true);
    createWithNote(user, "Lidl", "OFFER", 5000, "2026-04-01T09:00:00Z", true);
    createWithNote(user, "Unicredit Bank", "OFFER", 3000, "2026-04-01T09:00:00Z", true);
    createWithNote(user, "Volksbank", "OFFER", 5000, "2025-12-31T23:59:59Z", true);
    createWithNote(user, "Bank Unflagged", "OFFER", 5000, "2026-04-01T09:00:00Z", false);
    createWithNote(otherUser, "Other Bank", "OFFER", 5000, "2026-04-01T09:00:00Z", true);
    String[] filters = {
      "status",
      "INTERVIEW,OFFER",
      "q",
      "bank",
      "appliedOnFrom",
      "2026-01-01T00:00:00Z",
      "salaryMin",
      "4000",
      "hasImportantNote",
      "true",
      "sort",
      "salary,desc",
      "size",
      "2"
    };

    PageBody first = listJobApplications(user, filters);
    PageBody second = listJobApplications(user, append(filters, "page", "1"));

    assertThat(first.content()).containsExactly(high, middle);
    assertThat(second.content()).containsExactly(low);
    assertThat(first.page()).isEqualTo(new PageInfo(2, 0, 3, 2));
  }

  @ParameterizedTest
  @CsvSource(
    {
      "REJECTED, APPLIED",
      "OFFER, ACCEPTED",
      "OFFER, WITHDRAWN"
    }
  )
  void replace_changesTheStatusToAnyOther(String from, String to) throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody original = jobApplications.create(user, "Acme", from, "2026-11-02T09:30:00Z");

    var updated = readBody(
        jobApplications.put(user, original.id(), "Acme", to, "2026-11-02T09:30:00Z").andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(updated)
        .isEqualTo(
            new JobApplicationBody(
                original.id(),
                "Acme",
                "Dev",
                to,
                5000,
                "2026-11-02T09:30:00Z",
                original.createdAt(),
                updated.updatedAt(),
                false
            )
        );
  }

  @Test
  void list_withTheLowestPageAndTheLargestSize_returnsThatPage() throws Exception {
    TestUser user = registerAndLogin();
    jobApplications.create(user, "Lidl");

    PageBody page = listJobApplications(user, "page", "0", "size", "100");

    assertThat(page.page()).isEqualTo(new PageInfo(100, 0, 1, 1));
  }

  @Test
  void list_withAnEmptyPageAndSize_returnsTheDefaultPage() throws Exception {
    TestUser user = registerAndLogin();
    jobApplications.create(user, "Lidl");

    PageBody page = listJobApplications(user, "page", "", "size", "");

    assertThat(page.page()).isEqualTo(new PageInfo(20, 0, 1, 1));
  }

  @Test
  void list_pagedPastTheLastPage_returnsAnEmptyPage() throws Exception {
    TestUser user = registerAndLogin();
    jobApplications.create(user, "Lidl");

    PageBody page = listJobApplications(user, "page", "5");

    assertThat(page.content()).isEmpty();
    assertThat(page.page()).isEqualTo(new PageInfo(20, 5, 1, 1));
  }

  @ParameterizedTest
  @CsvSource(
    {
      "page, -1, must be greater than or equal to 0",
      "size, 0, must be greater than or equal to 1",
      "size, 101, must be less than or equal to 100"
    }
  )
  void list_pagedOutOfRange_returns400NamingIt(String parameter, String value, String message) throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, parameter, value).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody("Validation failed", "Request validation failed", List.of(new FieldErrorBody(parameter, message)))
    );
  }

  @ParameterizedTest
  @CsvSource(
    {
      "page, five",
      "page, 0x1F",
      "page, 1.5",
      "page, ' 5'",
      "page, 3000000000",
      "size, five",
      "size, #1F",
      "size, 2.5",
      "size, ' 5'",
      "size, 3000000000"
    }
  )
  void list_pagedByAValueThatIsNotAPlainInt32_returns400NamingIt(String parameter, String value) throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        listJobApplicationsWith(user, parameter, value).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error).isEqualTo(
        new ErrorBody("Bad Request", "Failed to convert '" + parameter + "' with value: '" + value + "'", null)
    );
  }

  @Test
  void list_byDefault_returnsTheNewestAppliedOnFirst() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody middle = jobApplications.create(user, "Lidl", "APPLIED", "2026-11-10T09:00:00Z");
    JobApplicationBody oldest = jobApplications.create(user, "Kaufland", "APPLIED", "2026-11-01T09:00:00Z");
    JobApplicationBody newest = jobApplications.create(user, "Billa", "APPLIED", "2026-11-20T09:00:00Z");

    assertThat(listJobApplications(user, "").content()).containsExactly(newest, middle, oldest);
  }

  @Test
  void list_byDefault_returnsTheNewestIdFirstWhenAppliedOnIsIdentical() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody first = jobApplications.create(user, "Lidl", "APPLIED", "2026-11-10T09:00:00Z");
    JobApplicationBody second = jobApplications.create(user, "Metro", "APPLIED", "2026-11-10T09:00:00Z");

    assertThat(listJobApplications(user, "").content()).containsExactly(second, first);
  }

  @Test
  void list_sortedByAppliedOnAscending_returnsTheOldestFirst() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody middle = jobApplications.create(user, "Lidl", "APPLIED", "2026-11-10T09:00:00Z");
    JobApplicationBody oldest = jobApplications.create(user, "Kaufland", "APPLIED", "2026-11-01T09:00:00Z");
    JobApplicationBody newest = jobApplications.create(user, "Billa", "APPLIED", "2026-11-20T09:00:00Z");

    assertThat(listJobApplications(user, "?sort=appliedOn,asc").content()).containsExactly(oldest, middle, newest);
  }

  @Test
  void list_sortedByUpdatedAtDescending_returnsTheMostRecentlyChangedFirst() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody lidl = jobApplications.create(user, "Lidl", "APPLIED", "2026-11-10T09:00:00Z");
    JobApplicationBody metro = jobApplications.create(user, "Metro", "APPLIED", "2026-11-10T09:00:00Z");
    var changedLidl = readBody(
        jobApplications.put(user, lidl.id(), "Lidl", "INTERVIEW", "2026-11-10T09:00:00Z").andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(listJobApplications(user, "?sort=updatedAt,desc").content()).containsExactly(changedLidl, metro);
  }

  @Test
  void list_sortedByCreatedAtAscending_returnsTheFirstAddedFirst() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody first = jobApplications.create(user, "Lidl", "APPLIED", "2026-11-10T09:00:00Z");
    JobApplicationBody second = jobApplications.create(user, "Metro", "APPLIED", "2026-11-20T09:00:00Z");

    assertThat(listJobApplications(user, "?sort=createdAt,asc").content()).containsExactly(first, second);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "id",
        "company",
        "position",
        "status",
        "salary",
        "appliedOn",
        "createdAt",
        "updatedAt"
      }
  )
  void list_canBeSortedByEveryDocumentedField(String field) throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody created = jobApplications.create(user, "Lidl");

    assertThat(listJobApplications(user, "?sort=" + field + ",asc").content()).containsExactly(created);
  }

  @Test
  void list_sortedByAFieldWithTies_breaksThemByNewestIdFirst() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody first = jobApplications.create(user, "Lidl", "APPLIED");
    JobApplicationBody second = jobApplications.create(user, "Metro", "APPLIED");

    assertThat(listJobApplications(user, "?sort=status,asc").content()).containsExactly(second, first);
  }

  @Test
  void replace_changesTheAppliedOn() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody original = jobApplications.create(user, "Acme", "APPLIED", "2026-11-02T09:30:00Z");

    var updated = readBody(
        jobApplications.put(user, original.id(), "Acme", "APPLIED", "2026-10-28T14:00:00Z").andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(updated).isEqualTo(
        new JobApplicationBody(
            original.id(),
            "Acme",
            "Dev",
            "APPLIED",
            5000,
            "2026-10-28T14:00:00Z",
            original.createdAt(),
            updated.updatedAt(),
            false
        )
    );
  }

  @Test
  void replace_keepsCreatedAt_andMovesUpdatedAtForward() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody original = jobApplications.create(user, "Acme", "APPLIED", "2026-11-02T09:30:00Z");

    var replaced = readBody(
        jobApplications.put(user, original.id(), "Acme", "INTERVIEW", "2026-11-02T09:30:00Z")
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );
    var fetched = jobApplications.fetch(user, original.id());

    assertThat(replaced.createdAt()).isEqualTo(original.createdAt());
    assertThat(replaced.updatedAt()).isAfter(original.updatedAt());
    assertThat(fetched).isEqualTo(replaced);
  }

  @Test
  void createAndReplace_ignoreTimestampsInTheBody() throws Exception {
    TestUser user = registerAndLogin();
    Instant beforeCreate = Instant.now().truncatedTo(ChronoUnit.MICROS);
    String forgedJobApplication = """
        {"company":"Acme","position":"Dev","status":"APPLIED","appliedOn":"2026-11-02T09:30:00Z",
        "createdAt":"2020-01-01T00:00:00Z","updatedAt":"2020-01-01T00:00:00Z"}""";

    var created = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(forgedJobApplication)
        )
            .andExpect(status().isCreated()),
        JobApplicationBody.class
    );
    var replaced = readBody(
        mockMvc.perform(
            put(JOB_APPLICATION_URL, created.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(forgedJobApplication)
        )
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(created.createdAt()).isAfterOrEqualTo(beforeCreate);
    assertThat(created.updatedAt()).isAfterOrEqualTo(beforeCreate);
    assertThat(replaced.createdAt()).isEqualTo(created.createdAt());
    assertThat(replaced.updatedAt()).isAfterOrEqualTo(created.updatedAt());
  }

  @Test
  void createAndReplace_ignoreHasImportantNoteInTheBody_andReplaceKeepsWhatTheNotesGiveIt() throws Exception {
    TestUser user = registerAndLogin();
    String forgedJobApplication = """
        {"company":"Acme","position":"Dev","status":"APPLIED","appliedOn":"2026-11-02T09:30:00Z",
        "hasImportantNote":%b}""";

    var created = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(forgedJobApplication.formatted(true))
        )
            .andExpect(status().isCreated()),
        JobApplicationBody.class
    );
    createNote(user, created.id(), "Call back", true);
    var replaced = readBody(
        mockMvc.perform(
            put(JOB_APPLICATION_URL, created.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(forgedJobApplication.formatted(false))
        )
            .andExpect(status().isOk()),
        JobApplicationBody.class
    );

    assertThat(created.hasImportantNote()).isFalse();
    assertThat(replaced.hasImportantNote()).isTrue();
    assertThat(jobApplications.fetch(user, created.id())).isEqualTo(replaced);
  }

  @Test
  void create_withAPlainTextBody_returnsTheSame415AsLogin() throws Exception {
    TestUser user = registerAndLogin();
    MockHttpServletResponse login = mockMvc
        .perform(post(LOGIN_URL).contentType(MediaType.TEXT_PLAIN).content("not json"))
        .andReturn()
        .getResponse();

    MockHttpServletResponse create = mockMvc.perform(
        post(JOB_APPLICATIONS_URL)
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
            .contentType(MediaType.TEXT_PLAIN)
            .content("not json")
    )
        .andExpect(status().isUnsupportedMediaType())
        .andReturn()
        .getResponse();

    assertThat(create.getContentType()).isEqualTo(login.getContentType());
    assertThat(create.getHeader(HttpHeaders.ACCEPT)).isEqualTo(login.getHeader(HttpHeaders.ACCEPT));
    assertThat(create.getContentAsString()).isEqualTo(login.getContentAsString());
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
        .containsExactlyInAnyOrder("company", "position", "status", "appliedOn");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "company",
        "position"
      }
  )
  void create_countsCompanyAndPositionInCodePoints_upTo100(String field) throws Exception {
    TestUser user = registerAndLogin();
    String hundredEmoji = "🚀".repeat(100);

    JobApplicationBody created = readBody(
        postJobApplicationWith(user, field, hundredEmoji).andExpect(status().isCreated()),
        JobApplicationBody.class
    );
    ErrorBody error = readBody(
        postJobApplicationWith(user, field, hundredEmoji + "🚀").andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(field.equals("company") ? created.company() : created.position()).isEqualTo(hundredEmoji);
    assertThat(error.errors()).containsExactly(new FieldErrorBody(field, "length must be at most 100 characters"));
  }

  @Test
  void create_withNegativeSalary_returns400() throws Exception {
    TestUser user = registerAndLogin();

    ErrorBody error = readBody(
        mockMvc.perform(
            post(JOB_APPLICATIONS_URL)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"company": "Acme", "position": "Dev", "status": "OFFER", "salary": -1,
                    "appliedOn": "2026-11-20T09:30:00Z"}""")
        )
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors()).extracting(FieldErrorBody::field).containsExactly("salary");
  }

  @Test
  void create_withAppliedOnInTheFuture_returns400() throws Exception {
    TestUser user = registerAndLogin();
    String anHourFromNow = Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.SECONDS).toString();

    ErrorBody error = readBody(
        jobApplications.post(user, "Acme", "APPLIED", anHourFromNow).andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors()).extracting(FieldErrorBody::field).containsExactly("appliedOn");
  }

  @Test
  void create_withAppliedOnFinerThanMicroseconds_returnsAndStoresItAtMicroseconds() throws Exception {
    TestUser user = registerAndLogin();

    var created = readBody(
        jobApplications.post(user, "Acme", "APPLIED", "2026-11-20T09:30:00.123456789Z").andExpect(status().isCreated()),
        JobApplicationBody.class
    );
    var fetched = jobApplications.fetch(user, created.id());

    // Postgres keeps microseconds, so the create response must not promise more than a later read returns.
    assertThat(created.appliedOn()).isEqualTo("2026-11-20T09:30:00.123456Z");
    assertThat(fetched).isEqualTo(created);
  }

  @Test
  void create_withDateOnlyAppliedOn_returns400() throws Exception {
    TestUser user = registerAndLogin();

    jobApplications.post(user, "Acme", "APPLIED", "2026-12-02").andExpect(status().isBadRequest());
  }

  @Test
  void create_withOffsetAppliedOn_returnsTheSameInstantInUtc() throws Exception {
    TestUser user = registerAndLogin();

    var created = readBody(
        jobApplications.post(user, "Acme", "APPLIED", "2026-11-20T11:30:00+02:00").andExpect(status().isCreated()),
        JobApplicationBody.class
    );

    assertThat(created.appliedOn()).isEqualTo("2026-11-20T09:30:00Z");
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
