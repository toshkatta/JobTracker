package com.todoratanasov.jobtracker.controller;

import com.todoratanasov.jobtracker.config.JwtProperties;
import com.todoratanasov.jobtracker.config.OpenApiConfig;
import com.todoratanasov.jobtracker.error.InvalidRefreshTokenException;
import com.todoratanasov.jobtracker.model.LoginRequest;
import com.todoratanasov.jobtracker.model.WebTokenResponse;
import com.todoratanasov.jobtracker.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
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

  /** Shared with the InvalidRefreshCookie response in {@link OpenApiConfig}. */
  public static final String CLEARED_SET_COOKIE_DESCRIPTION = "`refresh_token=; Path=" + REFRESH_COOKIE_PATH
      + "; Max-Age=0; ...`, which tells the browser to delete the cookie";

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
  @ApiResponse(responseCode = "429", ref = OpenApiConfig.TOO_MANY_REQUESTS)
  @PostMapping(ApiPaths.LOGIN)
  public ResponseEntity<WebTokenResponse> login(@Valid @RequestBody LoginRequest request) {
    var tokens = service.login(request);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken()).toString())
        .body(WebTokenResponse.from(tokens));
  }

  @Operation(
      summary = "Get a new access token (browser)",
      description = "No body: the browser sends the refresh_token cookie set by /api/auth/web/login. Returns a new "
          + "access token and rotates the cookie. Each cookie value can be used once; reusing an old one "
          + "revokes its whole token family."
  )
  @ApiResponse(
      responseCode = "200",
      description = "New access token issued and the cookie rotated",
      headers = @Header(
          name = HttpHeaders.SET_COOKIE,
          description = SET_COOKIE_DESCRIPTION,
          schema = @Schema(type = "string")
      )
  )
  @ApiResponse(responseCode = "401", ref = OpenApiConfig.INVALID_REFRESH_COOKIE)
  @PostMapping(ApiPaths.REFRESH)
  public ResponseEntity<WebTokenResponse> refresh(
      @Parameter(description = "Set by web login; the browser sends it automatically") @CookieValue(
          name = REFRESH_COOKIE,
          required = false
      ) @Nullable String refreshToken
  ) {
    if (refreshToken == null) {
      throw new InvalidRefreshTokenException();
    }
    var tokens = service.refresh(refreshToken);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken()).toString())
        .body(WebTokenResponse.from(tokens));
  }

  @Operation(
      summary = "Log out (browser)",
      description = "No body: the browser sends the refresh_token cookie. Revokes its whole token family and "
          + "clears the cookie. Always returns 204, even without a cookie or with an unknown one. "
          + "Already-issued access tokens stay valid until they expire."
  )
  @ApiResponse(
      responseCode = "204",
      description = "Token family revoked (or no or unknown cookie) and the cookie cleared",
      headers = @Header(
          name = HttpHeaders.SET_COOKIE,
          description = CLEARED_SET_COOKIE_DESCRIPTION,
          schema = @Schema(type = "string")
      )
  )
  @PostMapping(ApiPaths.LOGOUT)
  public ResponseEntity<Void> logout(
      @Parameter(description = "Set by web login; the browser sends it automatically") @CookieValue(
          name = REFRESH_COOKIE,
          required = false
      ) @Nullable String refreshToken
  ) {
    if (refreshToken != null) {
      service.logout(refreshToken);
    }
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, clearedRefreshCookie().toString())
        .build();
  }

  /** The cookie is useless once refresh has rejected it, so tell the browser to drop it. */
  @ExceptionHandler(InvalidRefreshTokenException.class)
  public ResponseEntity<ProblemDetail> handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .header(HttpHeaders.SET_COOKIE, clearedRefreshCookie().toString())
        .body(ex.toProblem());
  }

  private ResponseCookie refreshCookie(String refreshToken) {
    return buildRefreshCookie(refreshToken, jwtProperties.refreshTtl());
  }

  /** Same name and path as the real cookie, which a browser needs before it deletes it. */
  private static ResponseCookie clearedRefreshCookie() {
    return buildRefreshCookie("", Duration.ZERO);
  }

  private static ResponseCookie buildRefreshCookie(String value, Duration maxAge) {
    return ResponseCookie.from(REFRESH_COOKIE, value)
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path(REFRESH_COOKIE_PATH)
        .maxAge(maxAge)
        .build();
  }
}
