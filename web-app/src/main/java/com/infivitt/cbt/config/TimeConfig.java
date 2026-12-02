package com.infivitt.cbt.config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;

@Configuration
public class TimeConfig {

  /**
   * The one clock every service reads; tests swap in a fixed clock to drive exam windows. Its
   * instants are truncated to microseconds - Postgres' timestamptz precision - so a time returned
   * straight after a write is identical to the same time read back later.
   */
  @Bean
  public Clock clock() {
    return new MicrosecondClock(Clock.systemUTC());
  }

  /** JPA auditing (created_at / updated_at) reads the same clock as the services. */
  @Bean
  public DateTimeProvider auditingDateTimeProvider(Clock clock) {
    return () -> Optional.of(clock.instant());
  }

  /**
   * Microsecond-precision clock. Deliberately not {@code Clock.tick(base, 1µs)}: on Java 21 that
   * clock's {@code millis()} divides by the tick's whole milliseconds (zero for a sub-millisecond
   * tick) and throws ArithmeticException on every call.
   */
  static final class MicrosecondClock extends Clock {

    private final Clock base;

    MicrosecondClock(Clock base) {
      this.base = base;
    }

    @Override
    public Instant instant() {
      return base.instant().truncatedTo(ChronoUnit.MICROS);
    }

    @Override
    public long millis() {
      return base.millis();
    }

    @Override
    public ZoneId getZone() {
      return base.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return new MicrosecondClock(base.withZone(zone));
    }
  }
}
