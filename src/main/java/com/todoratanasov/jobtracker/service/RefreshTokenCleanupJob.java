package com.todoratanasov.jobtracker.service;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Two instances running this at once are harmless: the delete is idempotent. */
@Component
public class RefreshTokenCleanupJob {

  private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);

  private final RefreshTokenService refreshTokenService;

  public RefreshTokenCleanupJob(RefreshTokenService refreshTokenService) {
    this.refreshTokenService = refreshTokenService;
  }

  @Scheduled(cron = "${app.jwt.refresh-cleanup-cron}", zone = "UTC")
  public void deleteExpiredFamilies() {
    deleteExpiredFamilies(Instant.now());
  }

  /** Deletes the families expired at {@code now} and returns how many rows it deleted. */
  public int deleteExpiredFamilies(Instant now) {
    int deleted = refreshTokenService.deleteExpiredFamilies(now);
    log.info("Deleted {} refresh tokens of expired token families", deleted);
    return deleted;
  }
}
