package com.infivitt.cbt.config;

import java.time.Clock;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;

@Configuration
public class TimeConfig {

  /**
   * The one clock every service reads; tests swap in a fixed clock to drive exam windows. Ticks in
   * microseconds - Postgres' timestamptz precision - so a time returned straight after a write is
   * identical to the same time read back later.
   */
  @Bean
  public Clock clock() {
    return Clock.tick(Clock.systemUTC(), java.time.Duration.ofNanos(1_000));
  }

  /** JPA auditing (created_at / updated_at) reads the same clock as the services. */
  @Bean
  public DateTimeProvider auditingDateTimeProvider(Clock clock) {
    return () -> Optional.of(clock.instant());
  }
}
