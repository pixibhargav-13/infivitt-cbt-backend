package com.infivitt.cbt.assessment.service;

import com.infivitt.cbt.api.assessment.model.TestResponse;
import com.infivitt.cbt.api.assessment.model.TestReviewStatus;
import com.infivitt.cbt.api.assessment.model.TestSectionDto;
import com.infivitt.cbt.api.assessment.model.TestSettings;
import com.infivitt.cbt.api.assessment.model.TestStatus;
import com.infivitt.cbt.api.assessment.model.TestType;
import com.infivitt.cbt.assessment.db.TestEntity;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.common.util.Times;
import java.time.Instant;
import java.util.ArrayList;

public final class TestMapper {

  private TestMapper() {}

  public static String typeLabel(TestEntity.Kind kind) {
    return TestType.valueOf(kind.name()).getValue();
  }

  public static TestStatus status(TestSnapshot.Status s) {
    return switch (s) {
      case DRAFT -> TestStatus.DRAFT;
      case SCHEDULED -> TestStatus.SCHEDULED;
      case LIVE -> TestStatus.LIVE;
      case COMPLETED -> TestStatus.COMPLETED;
    };
  }

  public static TestSettings settings(TestEntity t) {
    return new TestSettings()
        .shuffleQuestions(t.isShuffleQuestions())
        .shuffleOptions(t.isShuffleOptions())
        .negativeMarking(t.isNegativeMarking())
        .showResult(t.isShowResult())
        .allowSolutions(t.isAllowSolutions())
        .fullscreen(t.isFullscreen())
        .tabSwitchLimit(t.getTabSwitchLimit())
        .calculator(t.isCalculator());
  }

  public static TestResponse toResponse(
      TestEntity t, Instant now, String className, double totalMarks, long started, long submitted, String authorName) {
    int questionCount = t.getSections().stream().mapToInt(s -> s.getQuestionIds().size()).sum();
    return new TestResponse()
        .id(t.getId())
        .title(t.getTitle())
        .type(TestType.valueOf(t.getType().name()))
        .classId(t.getClassId())
        .className(className)
        .sectionsFor(new ArrayList<>(t.getTargetSections()))
        .semester(t.getSemester())
        .sections(t.getSections().stream()
            .map(s -> new TestSectionDto().id(s.getId()).title(s.getTitle()).subjectId(s.getSubjectId())
                .questionIds(new ArrayList<>(s.getQuestionIds())))
            .toList())
        .durationMin(t.getDurationMin())
        .startAt(Times.toOffset(t.getStartAt()))
        .endAt(Times.toOffset(t.getEndAt()))
        .instructions(t.getInstructions())
        .settings(settings(t))
        .status(status(TestSnapshot.statusOf(t.isPublished(), t.getStartAt(), t.getEndAt(), now)))
        .published(t.isPublished())
        .publishedAt(Times.toOffset(t.getPublishedAt()))
        .reviewStatus(TestReviewStatus.valueOf(t.getReviewStatus().name()))
        .reviewNote(t.getReviewNote())
        .reviewedByName(t.getReviewedByName())
        .reviewedAt(Times.toOffset(t.getReviewedAt()))
        .submittedAt(Times.toOffset(t.getSubmittedAt()))
        .totalMarks(Numbers.round2(totalMarks))
        .questionCount(questionCount)
        .attemptCount((int) started)
        .submittedCount((int) submitted)
        .createdBy(t.getCreatedByTeacherId())
        .createdByName(authorName)
        .createdAt(Times.toOffset(t.getCreatedAt()))
        .updatedAt(Times.toOffset(t.getUpdatedAt()));
  }
}
