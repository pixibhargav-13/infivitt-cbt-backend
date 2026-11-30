package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.assessment.domain.TestScoringChangedEvent;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptAnswerRepository;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.db.AttemptRepository;
import com.infivitt.cbt.exam.domain.Answer;
import com.infivitt.cbt.exam.domain.ScoringEngine;
import com.infivitt.cbt.questionbank.domain.QuestionScoringChangedEvent;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs the {@link ScoringEngine} over an attempt and stores the outcome: a verdict and marks on each
 * answer row, totals on the attempt. Called on submit, on manual marking, and whenever a question's
 * answer key or a test's negative-marking setting changes after students have submitted.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScoringService {

  private final AttemptRepository attempts;
  private final AttemptAnswerRepository answers;
  private final TestLookup tests;
  private final QuestionLookup questions;

  @Transactional
  public ScoringEngine.Summary score(AttemptEntity attempt) {
    TestSnapshot test = tests.require(attempt.getTestId());
    Map<Long, QuestionSnapshot> qs = questions.byIds(test.allQuestionIds());
    return score(attempt, test, qs, answers.findByAttemptId(attempt.getId()));
  }

  @Transactional
  public ScoringEngine.Summary score(
      AttemptEntity attempt, TestSnapshot test, Map<Long, QuestionSnapshot> qs, List<AttemptAnswerEntity> rows) {
    Map<Long, Answer> given = new HashMap<>();
    Map<Long, Double> manual = new HashMap<>();
    for (AttemptAnswerEntity row : rows) {
      Answer a = row.answerValue();
      if (a != null) given.put(row.getQuestionId(), a);
      if (row.getManualMarks() != null) manual.put(row.getQuestionId(), row.getManualMarks());
    }
    ScoringEngine.Summary s = ScoringEngine.summarise(test, qs, given, manual);
    for (AttemptAnswerEntity row : rows) {
      ScoringEngine.QResult r = s.perQuestion().get(row.getQuestionId());
      if (r != null) {
        row.setVerdict(r.verdict());
        row.setAwarded(r.marks());
      }
    }
    attempt.setScore(s.score());
    attempt.setTotal(s.total());
    attempt.setPercent(s.percent());
    attempt.setCorrectCount(s.correct());
    attempt.setWrongCount(s.wrong());
    attempt.setPartialCount(s.partial());
    attempt.setSkippedCount(s.skipped());
    attempt.setPendingCount(s.pending());
    return s;
  }

  @EventListener
  @Transactional
  public void onQuestionChanged(QuestionScoringChangedEvent event) {
    List<AttemptEntity> affected = attempts.findSubmittedContaining(event.questionId());
    affected.forEach(this::score);
    if (!affected.isEmpty()) {
      log.info("Re-scored {} attempt(s) after question {} changed", affected.size(), event.questionId());
    }
  }

  @EventListener
  @Transactional
  public void onTestChanged(TestScoringChangedEvent event) {
    List<AttemptEntity> affected = attempts.findSubmittedByTest(event.testId());
    affected.forEach(this::score);
    log.info("Re-scored {} attempt(s) after test {} scoring settings changed", affected.size(), event.testId());
  }
}
