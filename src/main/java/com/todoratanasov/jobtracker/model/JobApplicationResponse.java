package com.todoratanasov.jobtracker.model;

import com.todoratanasov.jobtracker.entity.JobApplication;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record JobApplicationResponse(
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Job application id",
        example = ApiExamples.JOB_APPLICATION_ID
    ) UUID id,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Company you applied to",
        example = "Acme"
    ) String company,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Position title",
        example = "Backend Developer"
    ) String position,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Where the job application currently stands",
        example = "APPLIED"
    ) JobApplicationStatus status,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        types = {
          "integer",
          "null"
        },
        description = "Offered or expected salary, null when none is set",
        example = "5000"
    ) Integer salary,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "When you applied, as an ISO 8601 date-time in UTC (YYYY-MM-DDTHH:mm:ssZ). "
            + "Must not be in the future.",
        example = ApiExamples.TIMESTAMP
    ) Instant appliedOn,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "When the job application was added to the tracker (UTC), set by the server",
        example = ApiExamples.TIMESTAMP
    ) Instant createdAt,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "When the job application was last replaced (UTC), set by the server. It moves on every replace, "
            + "even one that changes nothing. Changes to its notes don't count.",
        example = ApiExamples.TIMESTAMP
    ) Instant updatedAt,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Whether at least one of the job application's notes is flagged important, set by the server; "
            + "false when it has no notes. The list's filter of the same name means the same. Changes to its notes "
            + "can change this without moving updatedAt.",
        example = "true"
    ) boolean hasImportantNote
) {
  public static JobApplicationResponse from(JobApplication entity) {
    return new JobApplicationResponse(
        entity.getId(),
        entity.getCompany(),
        entity.getPosition(),
        entity.getStatus(),
        entity.getSalary(),
        entity.getAppliedOn(),
        entity.getCreatedAt(),
        entity.getUpdatedAt(),
        entity.hasImportantNote()
    );
  }
}
