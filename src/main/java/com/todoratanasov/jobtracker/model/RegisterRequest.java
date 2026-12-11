package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @Schema(
        description = "Email address. Trimmed and lowercased before saving.",
        example = ApiExamples.EMAIL
    ) @NotBlank @Email @Size(max = 255) String email,
    @Schema(
        description = "A strong password between 8 and 128 characters",
        format = "password",
        minLength = 8,
        maxLength = 128,
        example = ApiExamples.PASSWORD
    ) @NotBlank @PasswordLength(min = 8, max = 128) String password
) {
}
