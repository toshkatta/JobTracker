package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.entity.RefreshToken;
import com.todoratanasov.jobtracker.repository.RefreshTokenRepository;
import com.todoratanasov.jobtracker.service.RefreshTokenCleanupJob;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * An exception to the black-box rule: no endpoint can tell a deleted refresh token from an expired one, so these
 * tests run the cleanup job with a chosen instant and count rows through the repository. Tokens are still created
 * through the endpoints.
 */
class RefreshTokenCleanupTest extends AbstractIntegrationTest {

  private final RefreshTokenCleanupJob cleanupJob;
  private final RefreshTokenRepository refreshTokenRepository;

  @Autowired
  RefreshTokenCleanupTest(RefreshTokenCleanupJob cleanupJob, RefreshTokenRepository refreshTokenRepository) {
    this.cleanupJob = cleanupJob;
    this.refreshTokenRepository = refreshTokenRepository;
  }

  private List<RefreshToken> tokensOf(UUID userId) {
    return refreshTokenRepository.findAll().stream().filter(token -> token.getUser().getId().equals(userId)).toList();
  }

  private Instant newestExpiry(UUID userId) {
    return expiries(userId).max(Comparator.naturalOrder()).orElseThrow();
  }

  private Instant oldestExpiry(UUID userId) {
    return expiries(userId).min(Comparator.naturalOrder()).orElseThrow();
  }

  private Stream<Instant> expiries(UUID userId) {
    return tokensOf(userId).stream().map(RefreshToken::getExpiresAt);
  }

  /** Rotates the user's login token once, so the family holds a used token and the newest one. Returns the newest. */
  private String rotate(TestUser user) throws Exception {
    return readBody(postRefresh(user.refreshToken()).andExpect(status().isOk()), TokenBody.class).refreshToken();
  }

  @Test
  void deleteExpiredFamilies_deletesAFamilyWhoseNewestTokenHasExpired_andLeavesOthersUntouched() throws Exception {
    TestUser userWithExpiredFamily = registerAndLogin();
    rotate(userWithExpiredFamily);
    // Logged in later, so its tokens expire later than every token of the first family.
    TestUser userWithValidFamily = registerAndLogin();
    rotate(userWithValidFamily);
    long rowsBefore = refreshTokenRepository.count();

    // Exactly the newest expiry: a token expires at its expires_at, as RefreshToken.isExpired says.
    int deleted = cleanupJob.deleteExpiredFamilies(newestExpiry(userWithExpiredFamily.id()));

    assertThat(tokensOf(userWithExpiredFamily.id())).isEmpty();
    assertThat(tokensOf(userWithValidFamily.id())).hasSize(2);
    assertThat(deleted).isEqualTo(rowsBefore - refreshTokenRepository.count());
  }

  @Test
  void deleteExpiredFamilies_keepsAFamilyWithAValidToken_soReuseOfAnExpiredUsedTokenStillRevokesIt() throws Exception {
    TestUser user = registerAndLogin();
    String newest = rotate(user);
    Instant usedExpiry = oldestExpiry(user.id());
    Instant newestExpiry = newestExpiry(user.id());
    Instant between = usedExpiry.plus(Duration.between(usedExpiry, newestExpiry).dividedBy(2));
    // Guards the test itself: equal expiries would leave no instant between them, and the test would prove nothing.
    assertThat(between).isAfter(usedExpiry).isBefore(newestExpiry);

    cleanupJob.deleteExpiredFamilies(between);

    assertThat(tokensOf(user.id())).hasSize(2);
    postRefresh(user.refreshToken()).andExpect(status().isUnauthorized());
    postRefresh(newest).andExpect(status().isUnauthorized());
  }
}
