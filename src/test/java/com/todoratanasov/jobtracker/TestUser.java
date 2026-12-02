package com.todoratanasov.jobtracker;

import java.util.UUID;

public record TestUser(UUID id, String email, String token, String refreshToken) {
  String authorization() {
    return "Bearer " + token;
  }
}
