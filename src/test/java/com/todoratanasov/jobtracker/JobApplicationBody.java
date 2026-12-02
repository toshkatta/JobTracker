package com.todoratanasov.jobtracker;

import java.time.Instant;
import java.util.UUID;

// appliedOn stays a String so tests see the exact text the API returns, including the Z suffix.
public record JobApplicationBody(
    UUID id,
    String company,
    String position,
    String status,
    Integer salary,
    String appliedOn,
    Instant createdAt,
    Instant updatedAt
) {

}
