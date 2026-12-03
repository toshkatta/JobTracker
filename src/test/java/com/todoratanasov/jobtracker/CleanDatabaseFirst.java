package com.todoratanasov.jobtracker;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Drops everything before migrating, so a database container reused from an earlier run starts as empty as a fresh
 * one, even if a migration was edited in between.
 */
@TestConfiguration
class CleanDatabaseFirst {

  @Bean
  FlywayMigrationStrategy cleanThenMigrate() {
    return flyway -> {
      flyway.clean();
      flyway.migrate();
    };
  }
}
