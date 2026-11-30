package com.infivitt.cbt.common.util;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** API contracts speak {@link OffsetDateTime}; the database speaks {@link Instant}. */
public final class Times {

  private Times() {}

  public static OffsetDateTime toOffset(Instant instant) {
    return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
  }

  public static Instant toInstant(OffsetDateTime odt) {
    return odt == null ? null : odt.toInstant();
  }
}
