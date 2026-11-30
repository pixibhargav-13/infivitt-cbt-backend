package com.infivitt.cbt.common.util;

import java.util.Locale;

public final class Text {

  private Text() {}

  /** Trimmed value, or null when blank. */
  public static String clean(String s) {
    if (s == null) return null;
    String t = s.trim();
    return t.isEmpty() ? null : t;
  }

  public static boolean isBlank(String s) {
    return s == null || s.isBlank();
  }

  public static String lowerEmail(String email) {
    String c = clean(email);
    return c == null ? null : c.toLowerCase(Locale.ROOT);
  }

  /** Lower-cased "contains" pattern for LIKE, or null when there is nothing to search for. */
  public static String likePattern(String q) {
    String c = clean(q);
    if (c == null) return null;
    String escaped =
        c.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    return "%" + escaped + "%";
  }

  public static String truncate(String s, int max) {
    if (s == null || s.length() <= max) return s;
    return s.substring(0, Math.max(0, max - 1)) + "…";
  }
}
