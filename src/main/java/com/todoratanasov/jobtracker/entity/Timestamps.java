package com.todoratanasov.jobtracker.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/** When an entity was created and when its own fields last changed, both set by the server. */
@Embeddable
public class Timestamps {

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant updatedAt;

  protected Timestamps() {
  }

  private Timestamps(Instant createdAt) {
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  /** Created now, and not changed since. */
  public static Timestamps start() {
    return new Timestamps(StoredInstant.now());
  }

  /** Records that the entity's own fields changed now. */
  public void touch() {
    this.updatedAt = StoredInstant.now();
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
