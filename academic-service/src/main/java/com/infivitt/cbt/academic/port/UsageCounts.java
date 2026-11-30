package com.infivitt.cbt.academic.port;

import java.util.Collection;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Null-safe access to the usage ports: absent implementations (module tests) read as "unused". */
@Component
@RequiredArgsConstructor
public class UsageCounts {

  private final ObjectProvider<QuestionUsagePort> questions;
  private final ObjectProvider<TestUsagePort> tests;

  public Map<Long, Long> questionsBySubject() {
    QuestionUsagePort p = questions.getIfAvailable();
    return p == null ? Map.of() : p.questionCountBySubject();
  }

  public Map<Long, Long> questionsByTeacher() {
    QuestionUsagePort p = questions.getIfAvailable();
    return p == null ? Map.of() : p.questionCountByTeacher();
  }

  public long questionsInChapters(Collection<Long> chapterIds) {
    QuestionUsagePort p = questions.getIfAvailable();
    return p == null || chapterIds.isEmpty() ? 0 : p.questionCountForChapters(chapterIds);
  }

  public Map<Long, Long> testsByTeacher() {
    TestUsagePort p = tests.getIfAvailable();
    return p == null ? Map.of() : p.testCountByTeacher();
  }

  public boolean classHasTests(Long classId) {
    TestUsagePort p = tests.getIfAvailable();
    return p != null && p.classHasTests(classId);
  }

  public boolean subjectHasTests(Long subjectId) {
    TestUsagePort p = tests.getIfAvailable();
    return p != null && p.subjectHasTests(subjectId);
  }
}
