package com.todoratanasov.jobtracker.controller;

import com.todoratanasov.jobtracker.config.OpenApiConfig;
import com.todoratanasov.jobtracker.model.UserResponse;
import com.todoratanasov.jobtracker.security.AuthenticatedUser;
import com.todoratanasov.jobtracker.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = OpenApiConfig.TAG_USERS)
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping(ApiPaths.USERS)
public class UserController {

  private final UserService service;

  public UserController(UserService service) {
    this.service = service;
  }

  @Operation(
      summary = "Get the signed-in user",
      description = "Returns the user the access token belongs to. Use it to show who is signed in, "
          + "or as a session check: a 401 means the client should go back to the login screen. A valid token "
          + "whose user no longer exists also gets 401, with a problem+json body."
  )
  @ApiResponse(responseCode = "200", description = "The signed-in user")
  @ApiResponse(responseCode = "401", ref = OpenApiConfig.UNAUTHORIZED)
  @GetMapping(ApiPaths.ME)
  public UserResponse me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
    return service.findSignedInUser(AuthenticatedUser.id(jwt));
  }
}
