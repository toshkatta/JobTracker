package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.media.Schema;

/** What browser clients receive: the refresh token travels in an HttpOnly cookie instead of the body. */
public record WebTokenResponse(
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "JWT to send as 'Authorization: Bearer <token>' on protected requests"
    ) String accessToken,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Always 'Bearer'",
        example = "Bearer"
    ) String tokenType,
    @Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        description = "Seconds until the access token expires",
        example = "900"
    ) long expiresIn
) {

  public static WebTokenResponse from(TokenResponse tokens) {
    return new WebTokenResponse(tokens.accessToken(), tokens.tokenType(), tokens.expiresIn());
  }
}
