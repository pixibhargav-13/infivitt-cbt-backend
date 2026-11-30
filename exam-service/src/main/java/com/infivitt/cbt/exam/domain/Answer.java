package com.infivitt.cbt.exam.domain;

import java.util.List;
import java.util.Map;

/**
 * A student's answer in canonical form, as stored. Exactly one member is meaningful per question
 * type: {@code selected} option ids, free {@code text}, or {@code matches} (left index -> index in
 * the answer key's right column - never the shuffled display position).
 */
public record Answer(List<String> selected, String text, Map<Integer, Integer> matches) {

  public static Answer ofSelected(List<String> ids) {
    return new Answer(List.copyOf(ids), null, null);
  }

  public static Answer ofText(String text) {
    return new Answer(null, text, null);
  }

  public static Answer ofMatches(Map<Integer, Integer> m) {
    return new Answer(null, null, Map.copyOf(m));
  }

  /** Same rule as the frontend's isAnswered(). */
  public static boolean isAnswered(Answer a) {
    if (a == null) return false;
    if (a.selected() != null) return !a.selected().isEmpty();
    if (a.matches() != null) return !a.matches().isEmpty();
    return a.text() != null && !a.text().trim().isEmpty();
  }
}
