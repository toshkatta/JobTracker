package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;

public record JobApplicationRequest(
    @Schema(
        description = "Company you applied to",
        maxLength = 100,
        example = "Acme"
    ) @NotBlank @TextLength(max = 100) String company,
    @Schema(
        description = "Position title",
        maxLength = 100,
        example = "Backend Developer"
    ) @NotBlank @TextLength(max = 100) String position,
    @Schema(
        description = "Where the job application currently stands",
        example = "APPLIED"
    ) @NotNull JobApplicationStatus status,
    @Schema(
        types = {
          "integer",
          "null"
        },
        description = "Offered or expected salary, optional",
        example = "5000"
    ) @PositiveOrZero Integer salary,
    @Schema(
        description = "When you applied, as an ISO 8601 date-time in UTC (YYYY-MM-DDTHH:mm:ssZ). "
            + "Must not be in the future.",
        example = ApiExamples.TIMESTAMP
    ) @NotNull @PastOrPresent Instant appliedOn
) {
}
