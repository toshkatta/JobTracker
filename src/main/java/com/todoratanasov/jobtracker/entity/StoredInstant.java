package com.todoratanasov.jobtracker.entity;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Every Instant an entity stores goes through here. Postgres keeps microseconds, so a finer Instant would differ
 * between the response built from the entity and a later read.
 */
public final class StoredInstant {

  private StoredInstant() {
  }

  public static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  public static Instant of(Instant instant) {
    return instant.truncatedTo(ChronoUnit.MICROS);
  }
}
