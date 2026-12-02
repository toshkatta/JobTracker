package com.todoratanasov.jobtracker;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import org.junit.jupiter.api.Test;

public class OpenApiDocsTest extends AbstractIntegrationTest {

  private static final String NOTE_PUT = "$.paths['/api/job-applications/{jobApplicationId}/notes/{noteId}'].put";

  @Test
  void openApiDocs_arePublic_andDescribeTheRealRoutes() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/job-applications']").exists())
        .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
        .andExpect(jsonPath("$.paths['/api/auth/web/login'].post.tags[0]").value("Authentication"))
        .andExpect(jsonPath("$.paths['/api/auth/web/login'].post.responses['200'].headers['Set-Cookie']").exists())
        .andExpect(
            jsonPath("$.paths['/api/auth/web/login'].post.responses['200'].content.*.schema.$ref")
                .value(hasItem("#/components/schemas/WebTokenResponse"))
        )
        .andExpect(jsonPath("$.components.schemas.WebTokenResponse.properties.refreshToken").doesNotExist())
        .andExpect(jsonPath("$.paths['/api/auth/web/refresh'].post.tags[0]").value("Authentication"))
        .andExpect(jsonPath("$.paths['/api/auth/web/refresh'].post.responses['200'].headers['Set-Cookie']").exists())
        .andExpect(
            jsonPath("$.paths['/api/auth/web/refresh'].post.responses['401'].$ref")
                .value("#/components/responses/InvalidRefreshCookie")
        )
        .andExpect(jsonPath("$.paths['/api/auth/web/logout'].post.tags[0]").value("Authentication"))
        .andExpect(jsonPath("$.paths['/api/auth/web/logout'].post.responses['204'].headers['Set-Cookie']").exists())
        .andExpect(jsonPath("$.components.responses.InvalidRefreshCookie.headers['Set-Cookie']").exists())
        .andExpect(
            jsonPath("$.components.responses.InvalidRefreshCookie.content.*.schema.$ref")
                .value(hasItem("#/components/schemas/Problem"))
        )
        .andExpect(jsonPath("$.paths['/api/users/me'].get.tags[0]").value("Users"))
        .andExpect(
            jsonPath("$.paths['/api/users/me'].get.responses['401'].$ref").value("#/components/responses/Unauthorized")
        )
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
        .andExpect(jsonPath("$.paths['/api/job-applications/{id}'].get.responses['200']").exists())
        .andExpect(jsonPath("$.paths['/api/job-applications/{id}'].get.responses['404']").exists())
        .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['401']").exists())
        .andExpect(jsonPath(NOTE_PUT + ".tags[0]").value("Notes"))
        .andExpect(jsonPath(NOTE_PUT + ".summary").value("Edit a note"))
        .andExpect(jsonPath(NOTE_PUT + ".responses['200']").exists())
        .andExpect(jsonPath(NOTE_PUT + ".responses['400']").exists())
        .andExpect(jsonPath(NOTE_PUT + ".responses['404']").exists())
        .andExpect(jsonPath("$.components.schemas.Problem").exists());
  }

  @Test
  void openApiDocs_listAllSixJobApplicationStatuses() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(
            jsonPath("$.components.schemas.JobApplicationRequest.properties.status.enum")
                .value(contains("APPLIED", "INTERVIEW", "OFFER", "ACCEPTED", "REJECTED", "WITHDRAWN"))
        );
  }

  @Test
  void openApiDocs_listTagsInTheIntendedOrder() throws Exception {
    mockMvc.perform(get(ApiPaths.API_DOCS))
        .andExpect(jsonPath("$.tags[0].name").value("Authentication"))
        .andExpect(jsonPath("$.tags[1].name").value("Users"))
        .andExpect(jsonPath("$.tags[2].name").value("Job applications"))
        .andExpect(jsonPath("$.tags[3].name").value("Notes"));
  }
}
