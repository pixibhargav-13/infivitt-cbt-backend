package com.infivitt.cbt.questionbank.domain;

public enum QuestionKind {
  MCQ,
  MSQ,
  TRUE_FALSE,
  FILL_BLANK,
  NUMERIC,
  MATCH,
  ASSERTION,
  SHORT,
  LONG;

  /** Option-based types answered by picking option ids. */
  public boolean usesOptions() {
    return this == MCQ || this == MSQ || this == TRUE_FALSE || this == ASSERTION;
  }

  /** Answered in prose and marked by a teacher. */
  public boolean isManual() {
    return this == SHORT || this == LONG;
  }
}
