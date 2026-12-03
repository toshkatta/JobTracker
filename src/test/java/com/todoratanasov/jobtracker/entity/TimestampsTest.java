package com.todoratanasov.jobtracker.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

public class TimestampsTest {

  @Test
  void storedInstant_keepsMicroseconds_andDropsNanoseconds() {
    assertThat(StoredInstant.of(Instant.parse("2026-11-02T09:30:00.123456789Z")))
        .isEqualTo(Instant.parse("2026-11-02T09:30:00.123456Z"));
  }

  @Test
  void storedInstantNow_hasNoNanoseconds() {
    assertThat(StoredInstant.now().getNano() % 1000).isZero();
  }

  @Test
  void start_setsCreatedAtAndUpdatedAtToTheSameMoment() {
    Instant before = Instant.now().truncatedTo(ChronoUnit.MICROS);

    Timestamps timestamps = Timestamps.start();

    assertThat(timestamps.getCreatedAt()).isEqualTo(timestamps.getUpdatedAt()).isAfterOrEqualTo(before);
    assertThat(timestamps.getCreatedAt().getNano() % 1000).isZero();
  }

  @Test
  void touch_movesUpdatedAt_andLeavesCreatedAt() throws Exception {
    Timestamps timestamps = Timestamps.start();
    Instant createdAt = timestamps.getCreatedAt();
    Thread.sleep(1);

    timestamps.touch();

    assertThat(timestamps.getCreatedAt()).isEqualTo(createdAt);
    assertThat(timestamps.getUpdatedAt()).isAfter(createdAt);
    assertThat(timestamps.getUpdatedAt().getNano() % 1000).isZero();
  }
}
