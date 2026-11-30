package com.infivitt.cbt.questionbank.service;

import com.infivitt.cbt.academic.port.QuestionUsagePort;
import com.infivitt.cbt.questionbank.db.QuestionRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionUsageAdapter implements QuestionUsagePort {

  private final QuestionRepository questions;

  @Override
  public Map<Long, Long> questionCountBySubject() {
    return toMap(questions.countPerSubject());
  }

  @Override
  public Map<Long, Long> questionCountByTeacher() {
    return toMap(questions.countPerTeacher());
  }

  @Override
  public long questionCountForChapters(Collection<Long> chapterIds) {
    return chapterIds.isEmpty() ? 0 : questions.countInChapters(chapterIds);
  }

  private static Map<Long, Long> toMap(List<Object[]> rows) {
    Map<Long, Long> out = new HashMap<>();
    for (Object[] r : rows) out.put((Long) r[0], ((Number) r[1]).longValue());
    return out;
  }
}
