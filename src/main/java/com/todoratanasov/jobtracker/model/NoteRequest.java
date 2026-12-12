package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record NoteRequest(
    @Schema(
        description = "Note content",
        maxLength = 2000,
        example = "Prioritize this one"
    ) @NotBlank @TextLength(max = 2000) String content,
    @Schema(
        types = {
          "boolean",
          "null"
        },
        description = "Whether or not the note is considered important, optional, defaults to false",
        example = "false"
    ) Boolean important
) {
}
