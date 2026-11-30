package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.exam.model.AttemptResult;
import com.infivitt.cbt.api.exam.model.QStatus;
import com.infivitt.cbt.api.exam.model.QuestionType;
import com.infivitt.cbt.api.exam.model.ResultOption;
import com.infivitt.cbt.api.exam.model.ResultPair;
import com.infivitt.cbt.api.exam.model.ResultQuestion;
import com.infivitt.cbt.api.exam.model.ResultSummary;
import com.infivitt.cbt.api.exam.model.SectionScore;
import com.infivitt.cbt.api.exam.model.Verdict;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptAnswerRepository;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.db.AttemptRepository;
import com.infivitt.cbt.exam.domain.Answer;
import com.infivitt.cbt.exam.domain.Grades;
import com.infivitt.cbt.exam.domain.Ranking;
import com.infivitt.cbt.exam.domain.ScoringEngine;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ResultService {

  private final AttemptRepository attempts;
  private final AttemptAnswerRepository answers;
  private final TestLookup tests;
  private final QuestionLookup questions;
  private final AcademicLookup academic;
  private final ExamAccess access;
  private final ExamProperties properties;
  private final Clock clock;

  @Transactional(readOnly = true)
  public AttemptResult forAttempt(Long attemptId) {
    AttemptEntity a = attempts.findById(attemptId).orElseThrow(() -> Exceptions.notFound("Attempt", attemptId));
    TestSnapshot test = tests.require(a.getTestId());
    AuthenticatedUser me = CurrentUser.get();
    if (me.isStudent()) {
      if (!a.getStudentId().equals(me.studentId())) throw Exceptions.notFound("Attempt", attemptId);
    } else {
      access.requireStaffView(test);
    }
    return build(a, test, !me.isStudent());
  }

  @Transactional(readOnly = true)
  public AttemptResult forMyTest(Long testId) {
    Long studentId = CurrentUser.requireStudentId();
    AttemptEntity a = attempts.findByTestIdAndStudentId(testId, studentId)
        .orElseThrow(() -> Exceptions.notFound("Result for test", testId));
    return build(a, tests.require(testId), false);
  }

  private AttemptResult build(AttemptEntity a, TestSnapshot test, boolean staff) {
    if (!a.isSubmitted()) {
      if (!staff) throw new BusinessRuleException("This test hasn't been submitted yet.");
    }
    AcademicLookup.StudentInfo student = academic.requireStudent(a.getStudentId());
    boolean resultVisible = staff || (a.isSubmitted() && test.settings().showResult());
    boolean windowClosed = clock.instant().isAfter(test.endAt());
    boolean solutionsVisible = staff
        || (resultVisible && test.settings().allowSolutions() && (!properties.isSolutionsAfterWindowCloses() || windowClosed));

    AttemptResult r = new AttemptResult()
        .attemptId(a.getId())
        .testId(test.id())
        .testTitle(test.title())
        .studentId(student.id())
        .studentName(student.name())
        .rollNo(student.rollNo())
        .section(student.section())
        .startedAt(Times.toOffset(a.getStartedAt()))
        .submittedAt(Times.toOffset(a.getSubmittedAt()))
        .submitReason(a.getSubmitReason())
        .timeTakenSec(a.isSubmitted() ? Math.max(0, Duration.between(a.getStartedAt(), a.getSubmittedAt()).getSeconds()) : null)
        .tabSwitches(a.getTabSwitches())
        .resultVisible(resultVisible)
        .solutionsVisible(solutionsVisible);
    if (!resultVisible) return r;

    Map<Long, QuestionSnapshot> qs = questions.byIds(test.allQuestionIds());
    List<AttemptAnswerEntity> rows = answers.findByAttemptId(a.getId());
    Map<Long, AttemptAnswerEntity> byQ = rows.stream().collect(Collectors.toMap(AttemptAnswerEntity::getQuestionId, Function.identity()));

    // Score from the stored rows (the same engine that wrote them), for the per-section split.
    Map<Long, Answer> given = new HashMap<>();
    Map<Long, Double> manual = new HashMap<>();
    rows.forEach(row -> {
      if (row.answerValue() != null) given.put(row.getQuestionId(), row.answerValue());
      if (row.getManualMarks() != null) manual.put(row.getQuestionId(), row.getManualMarks());
    });
    ScoringEngine.Summary s = ScoringEngine.summarise(test, qs, given, manual);
    Grades.Grade g = Grades.of(s.percent());
    r.summary(new ResultSummary()
        .score(s.score()).total(s.total()).percent(s.percent()).grade(g.grade()).gradeColor(g.color())
        .correct(s.correct()).wrong(s.wrong()).partial(s.partial()).skipped(s.skipped()).pending(s.pending()));
    r.sections(s.sections().stream()
        .map(x -> new SectionScore().id(x.id()).title(x.title()).subjectId(x.subjectId()).score(x.score()).total(x.total())
            .correct(x.correct()).wrong(x.wrong()).skipped(x.skipped()))
        .toList());

    if (a.isSubmitted()) {
      List<AttemptEntity> sorted = Ranking.sorted(attempts.findSubmittedByTest(test.id()));
      Ranking.Position pos = Ranking.position(sorted, a.getId());
      Ranking.ClassFigures fig = Ranking.figures(sorted);
      if (pos != null) r.rank(pos.rank()).outOf(pos.outOf()).percentile(pos.percentile());
      r.classAverage(fig.average()).highest(fig.highest());
    }

    List<ResultQuestion> out = new ArrayList<>();
    int number = 1;
    for (TestSnapshot.Section sec : test.sections()) {
      for (Long qid : sec.questionIds()) {
        QuestionSnapshot q = qs.get(qid);
        if (q == null) continue;
        AttemptAnswerEntity row = byQ.get(qid);
        ScoringEngine.QResult res = s.perQuestion().get(qid);
        out.add(question(q, sec.id(), number++, row, res, test.settings().negativeMarking(), solutionsVisible));
      }
    }
    r.questions(out);
    return r;
  }

  private static ResultQuestion question(
      QuestionSnapshot q, Long sectionId, int number, AttemptAnswerEntity row, ScoringEngine.QResult res,
      boolean negativeOn, boolean solutions) {
    ResultQuestion rq = new ResultQuestion()
        .questionId(q.id())
        .sectionId(sectionId)
        .number(number)
        .type(QuestionType.valueOf(q.type().name()))
        .subjectId(q.subjectId())
        .chapterId(q.chapterId())
        .text(q.text())
        .reason(q.reason())
        .marks(q.marks())
        .negative(negativeOn ? q.negative() : 0.0)
        .answer(row == null ? null : PaperView.toCanonicalPayload(row.answerValue()))
        .status(row == null ? QStatus.NOTVISITED : QStatus.fromValue(row.getStatus().wire()))
        .verdict(res == null ? Verdict.SKIPPED : Verdict.fromValue(res.verdict().name().toLowerCase()))
        .awarded(res == null ? 0.0 : res.marks())
        .timeSpentSec(row == null ? 0 : row.getTimeSpentSec())
        .evaluatorRemark(row == null ? null : row.getEvaluatorRemark());
    if (q.type().usesOptions()) {
      rq.options(q.options().stream().map(o -> new ResultOption().id(o.id()).text(o.text())).toList());
    }
    // Pairs in key order reveal the key, so they travel only with the solutions.
    if (q.type() == QuestionKind.MATCH && solutions) {
      rq.pairs(q.pairs().stream().map(p -> new ResultPair().left(p.left()).right(p.right())).toList());
    }
    if (solutions) {
      rq.correct(new ArrayList<>(q.correct()))
          .answerText(q.answerText())
          .numericValue(q.numericValue())
          .numericTolerance(q.numericTolerance())
          .explanation(q.explanation());
    }
    return rq;
  }
}
