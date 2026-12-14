package com.todoratanasov.jobtracker;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;

final class JobApplicationClient {

  static final String URL = ApiPaths.API_PREFIX + ApiPaths.JOB_APPLICATIONS;
  static final String DEFAULT_APPLIED_ON = "2026-11-02T09:30:00Z";

  private final MockMvc mockMvc;
  private final JsonMapper jsonMapper;

  JobApplicationClient(MockMvc mockMvc, JsonMapper jsonMapper) {
    this.mockMvc = mockMvc;
    this.jsonMapper = jsonMapper;
  }

  JobApplicationBody create(TestUser user, String company) throws Exception {
    return create(user, company, "APPLIED");
  }

  JobApplicationBody create(TestUser user, String company, String status) throws Exception {
    return create(user, company, status, DEFAULT_APPLIED_ON);
  }

  JobApplicationBody create(TestUser user, String company, String status, String appliedOn) throws Exception {
    String json = post(user, company, status, appliedOn)
        .andExpect(status().isCreated())
        .andReturn()
        .getResponse()
        .getContentAsString();

    return jsonMapper.readValue(json, JobApplicationBody.class);
  }

  JobApplicationBody fetch(TestUser user, UUID id) throws Exception {
    String json = mockMvc.perform(
        MockMvcRequestBuilders.get(URL + "/{id}", id).header(HttpHeaders.AUTHORIZATION, user.authorization())
    )
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();

    return jsonMapper.readValue(json, JobApplicationBody.class);
  }

  /** Sends the POST without checking the outcome, for tests that expect it to fail. */
  ResultActions post(TestUser user, String company, String status, String appliedOn) throws Exception {
    return mockMvc.perform(
        MockMvcRequestBuilders.post(URL)
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
            .contentType(MediaType.APPLICATION_JSON)
            .content(jobApplication(company, status, appliedOn))
    );
  }

  /** Sends the PUT without checking the outcome. */
  ResultActions put(TestUser user, UUID id, String company, String status, String appliedOn) throws Exception {
    return mockMvc.perform(
        MockMvcRequestBuilders.put(URL + "/{id}", id)
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
            .contentType(MediaType.APPLICATION_JSON)
            .content(jobApplication(company, status, appliedOn))
    );
  }

  // Position and salary are fixed, so tests can expect "Dev" and 5000 back.
  private static String jobApplication(String company, String status, String appliedOn) {
    return """
        {"company":"%s","position":"Dev","status":"%s","salary":5000,"appliedOn":"%s"}"""
        .formatted(company, status, appliedOn);
  }
}
