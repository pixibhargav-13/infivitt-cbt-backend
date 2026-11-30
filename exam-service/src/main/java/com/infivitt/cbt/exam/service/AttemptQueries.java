package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptAnswerRepository;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.db.AttemptRepository;
import com.infivitt.cbt.exam.domain.Verdict;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read access to attempts for the report module. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttemptQueries {

  private final AttemptRepository attempts;
  private final AttemptAnswerRepository answers;

  public List<AttemptEntity> byTests(Collection<Long> testIds) {
    return testIds.isEmpty() ? List.of() : attempts.findByTestIds(testIds);
  }

  public List<AttemptEntity> submittedByTests(Collection<Long> testIds) {
    return testIds.isEmpty() ? List.of() : attempts.findSubmittedByTests(testIds);
  }

  public List<AttemptEntity> submittedByStudent(Long studentId) {
    return attempts.findSubmittedByStudent(studentId);
  }

  public List<AttemptAnswerEntity> answersOf(Collection<Long> attemptIds) {
    return attemptIds.isEmpty() ? List.of() : answers.findByAttemptIds(attemptIds);
  }

  /** Question ids of every answer still waiting for a teacher's marks. */
  public List<Long> pendingQuestionIds() {
    return answers.findPendingQuestionIds(Verdict.PENDING);
  }
}
