package com.infivitt.cbt.common.util;

public final class Numbers {

  private Numbers() {}

  /** Two-decimal rounding used for every score shown to people (same rule as the frontend). */
  public static double round2(double n) {
    return Math.round(n * 100.0) / 100.0;
  }

  public static double nz(Double d) {
    return d == null ? 0.0 : d;
  }

  public static int nz(Integer i) {
    return i == null ? 0 : i;
  }

  public static boolean isTrue(Boolean b) {
    return Boolean.TRUE.equals(b);
  }
}
