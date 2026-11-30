package com.infivitt.cbt.questionbank.service;

import com.infivitt.cbt.questionbank.db.QuestionRepository;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read access to questions for the assessment, exam and report modules. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionLookup {

  private final QuestionRepository questions;

  /** Snapshots by id, including deleted questions (existing tests and results still use them). */
  public Map<Long, QuestionSnapshot> byIds(Collection<Long> ids) {
    Map<Long, QuestionSnapshot> out = new LinkedHashMap<>();
    if (ids == null || ids.isEmpty()) return out;
    questions.findAnyByIds(ids).forEach(q -> out.put(q.getId(), QuestionMapper.toSnapshot(q)));
    return out;
  }

  public long activeCount() {
    return questions.countActive();
  }

  public long countInSubjects(Collection<Long> subjectIds) {
    return subjectIds == null || subjectIds.isEmpty() ? 0 : questions.countInSubjects(subjectIds);
  }

  public long countByTeacher(Long teacherId) {
    return questions.countByTeacher(teacherId);
  }

  public Map<Long, Long> countPerSubject() {
    Map<Long, Long> out = new LinkedHashMap<>();
    for (Object[] r : questions.countPerSubject()) out.put((Long) r[0], ((Number) r[1]).longValue());
    return out;
  }
}
