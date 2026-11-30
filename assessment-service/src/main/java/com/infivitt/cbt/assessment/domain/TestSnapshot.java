package com.infivitt.cbt.assessment.domain;

import java.time.Instant;
import java.util.List;

/** Immutable view of a test paper for the exam and report modules. */
public record TestSnapshot(
    Long id,
    String title,
    String typeLabel,
    Long classId,
    int semester,
    int durationMin,
    Instant startAt,
    Instant endAt,
    String instructions,
    Settings settings,
    boolean published,
    List<String> targetSections,
    List<Section> sections,
    Long createdByTeacherId) {

  public record Settings(
      boolean shuffleQuestions,
      boolean shuffleOptions,
      boolean negativeMarking,
      boolean showResult,
      boolean allowSolutions,
      boolean fullscreen,
      int tabSwitchLimit,
      boolean calculator) {}

  public record Section(Long id, String title, Long subjectId, List<Long> questionIds) {}

  public enum Status {
    DRAFT,
    SCHEDULED,
    LIVE,
    COMPLETED
  }

  public Status status(Instant now) {
    return statusOf(published, startAt, endAt, now);
  }

  /** Draft until published; then by the clock. The only place this rule lives. */
  public static Status statusOf(boolean published, Instant startAt, Instant endAt, Instant now) {
    if (!published) return Status.DRAFT;
    if (now.isBefore(startAt)) return Status.SCHEDULED;
    if (now.isAfter(endAt)) return Status.COMPLETED;
    return Status.LIVE;
  }

  public List<Long> allQuestionIds() {
    return sections.stream().flatMap(s -> s.questionIds().stream()).toList();
  }

  public List<Long> subjectIds() {
    return sections.stream().map(Section::subjectId).distinct().toList();
  }
}
