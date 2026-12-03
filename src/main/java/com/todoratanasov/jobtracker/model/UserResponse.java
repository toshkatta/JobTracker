package com.todoratanasov.jobtracker.model;

import com.todoratanasov.jobtracker.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record UserResponse(
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "User id",
        example = ApiExamples.USER_ID
    ) UUID id,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Email, lowercased",
        example = ApiExamples.EMAIL
    ) String email
) {

  public static UserResponse from(User user) {
    return new UserResponse(user.getId(), user.getEmail());
  }
}
