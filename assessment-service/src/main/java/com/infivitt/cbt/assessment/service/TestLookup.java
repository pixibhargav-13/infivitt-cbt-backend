package com.infivitt.cbt.assessment.service;

import com.infivitt.cbt.assessment.db.TestEntity;
import com.infivitt.cbt.assessment.db.TestRepository;
import com.infivitt.cbt.assessment.db.TestSectionEntity;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.common.exception.Exceptions;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read access to test papers for the exam and report modules. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TestLookup {

  private final TestRepository tests;

  public TestSnapshot require(Long id) {
    return tests.findById(id).map(TestLookup::toSnapshot).orElseThrow(() -> Exceptions.notFound("Test", id));
  }

  public Map<Long, TestSnapshot> byIds(Collection<Long> ids) {
    Map<Long, TestSnapshot> out = new LinkedHashMap<>();
    if (ids == null || ids.isEmpty()) return out;
    tests.findWithSections(ids).forEach(t -> out.put(t.getId(), toSnapshot(t)));
    return out;
  }

  public List<TestSnapshot> all(Long classId) {
    return tests.findAllWithSections(classId).stream().map(TestLookup::toSnapshot).toList();
  }

  /** Published tests a student of this class section may see. */
  public List<TestSnapshot> publishedFor(Long classId, String section) {
    return tests.findPublishedFor(classId, section).stream().map(TestLookup::toSnapshot).toList();
  }

  public static TestSnapshot toSnapshot(TestEntity t) {
    return new TestSnapshot(
        t.getId(),
        t.getTitle(),
        TestMapper.typeLabel(t.getType()),
        t.getClassId(),
        t.getSemester(),
        t.getDurationMin(),
        t.getStartAt(),
        t.getEndAt(),
        t.getInstructions(),
        new TestSnapshot.Settings(
            t.isShuffleQuestions(),
            t.isShuffleOptions(),
            t.isNegativeMarking(),
            t.isShowResult(),
            t.isAllowSolutions(),
            t.isFullscreen(),
            t.getTabSwitchLimit(),
            t.isCalculator()),
        t.isPublished(),
        List.copyOf(t.getTargetSections()),
        t.getSections().stream().map(TestLookup::section).toList(),
        t.getCreatedByTeacherId());
  }

  private static TestSnapshot.Section section(TestSectionEntity s) {
    return new TestSnapshot.Section(s.getId(), s.getTitle(), s.getSubjectId(), List.copyOf(s.getQuestionIds()));
  }
}
