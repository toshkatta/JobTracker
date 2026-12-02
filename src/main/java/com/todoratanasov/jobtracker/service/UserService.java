package com.todoratanasov.jobtracker.service;

import com.todoratanasov.jobtracker.error.SignedInUserMissingException;
import com.todoratanasov.jobtracker.model.UserResponse;
import com.todoratanasov.jobtracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

  private final UserRepository userRepository;

  public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Transactional(readOnly = true)
  public UserResponse findSignedInUser(UUID userId) {
    return userRepository.findById(userId)
        .map(UserResponse::from)
        .orElseThrow(() -> new SignedInUserMissingException(userId));
  }
}
