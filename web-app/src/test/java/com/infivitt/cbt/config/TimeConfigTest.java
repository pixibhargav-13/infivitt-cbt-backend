package com.infivitt.cbt.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TimeConfigTest {

  @Test
  void clockTruncatesToMicrosAndMillisWorks() {
    Clock fixed = Clock.fixed(Instant.parse("2026-12-02T10:15:30.123456789Z"), ZoneOffset.UTC);
    Clock clock = new TimeConfig.MicrosecondClock(fixed);
    assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-02T10:15:30.123456Z"));
    // Regression: Clock.tick(base, 1µs).millis() throws "/ by zero" on Java 21.
    assertThat(clock.millis()).isEqualTo(fixed.millis());
  }

  @Test
  void productionClockMillisDoesNotThrow() {
    assertThat(new TimeConfig().clock().millis()).isPositive();
  }
}
