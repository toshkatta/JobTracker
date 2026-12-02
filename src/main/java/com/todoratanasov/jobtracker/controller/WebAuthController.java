package com.todoratanasov.jobtracker.controller;

import com.todoratanasov.jobtracker.config.JwtProperties;
import com.todoratanasov.jobtracker.config.OpenApiConfig;
import com.todoratanasov.jobtracker.model.LoginRequest;
import com.todoratanasov.jobtracker.model.WebTokenResponse;
import com.todoratanasov.jobtracker.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Browser variant of the auth endpoints. Tokens are issued by the shared {@link AuthService}; only the
 * refresh token's transport differs: an HttpOnly cookie scoped to this controller's path.
 */
@RestController
@RequestMapping(ApiPaths.AUTH + ApiPaths.WEB)
@Tag(name = OpenApiConfig.TAG_AUTH)
public class WebAuthController {

  static final String REFRESH_COOKIE = "refresh_token";
  static final String REFRESH_COOKIE_PATH = ApiPaths.API_PREFIX + ApiPaths.AUTH + ApiPaths.WEB;

  private static final String SET_COOKIE_DESCRIPTION = "`refresh_token=<token>; Path=" + REFRESH_COOKIE_PATH
      + "; Max-Age=<refresh TTL in seconds>; Secure; HttpOnly; SameSite=Strict`";

  private final AuthService service;
  private final JwtProperties jwtProperties;

  public WebAuthController(AuthService service, JwtProperties jwtProperties) {
    this.service = service;
    this.jwtProperties = jwtProperties;
  }

  @Operation(
      summary = "Log in (browser)",
      description = "Same body as /api/auth/login. Returns a short-lived access token in the body and sets the "
          + "single-use refresh token in an HttpOnly cookie that page scripts cannot read."
  )
  @ApiResponse(
      responseCode = "200",
      description = "Logged in",
      headers = @Header(
          name = HttpHeaders.SET_COOKIE,
          description = SET_COOKIE_DESCRIPTION,
          schema = @Schema(type = "string")
      )
  )
  @ApiResponse(responseCode = "400", ref = OpenApiConfig.BAD_REQUEST)
  @ApiResponse(responseCode = "401", ref = OpenApiConfig.INVALID_CREDENTIALS)
  @PostMapping(ApiPaths.LOGIN)
  public ResponseEntity<WebTokenResponse> login(@Valid @RequestBody LoginRequest request) {
    var tokens = service.login(request);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken()).toString())
        .body(WebTokenResponse.from(tokens));
  }

  private ResponseCookie refreshCookie(String refreshToken) {
    return ResponseCookie.from(REFRESH_COOKIE, refreshToken)
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path(REFRESH_COOKIE_PATH)
        .maxAge(jwtProperties.refreshTtl())
        .build();
  }
}
