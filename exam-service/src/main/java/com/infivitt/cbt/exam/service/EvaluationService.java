package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.exam.model.EvaluationItem;
import com.infivitt.cbt.api.exam.model.QuestionType;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptAnswerRepository;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.db.AttemptRepository;
import com.infivitt.cbt.exam.domain.Answer;
import com.infivitt.cbt.exam.domain.Verdict;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Teacher marking of SHORT / LONG answers. */
@Service
@RequiredArgsConstructor
public class EvaluationService {

  private final AttemptRepository attempts;
  private final AttemptAnswerRepository answers;
  private final TestLookup tests;
  private final QuestionLookup questions;
  private final AcademicLookup academic;
  private final ScoringService scoring;
  private final ExamAccess access;
  private final Clock clock;

  @Transactional(readOnly = true)
  public List<EvaluationItem> queue(Long testId, boolean includeEvaluated) {
    List<AttemptAnswerEntity> rows = answers.findEvaluationWork(Verdict.PENDING, includeEvaluated, testId);
    if (rows.isEmpty()) return List.of();
    Map<Long, QuestionSnapshot> qs = questions.byIds(rows.stream().map(AttemptAnswerEntity::getQuestionId).collect(Collectors.toSet()));
    Set<Long> markable = access.markableSubjects();
    rows = rows.stream()
        .filter(r -> qs.containsKey(r.getQuestionId()) && qs.get(r.getQuestionId()).type().isManual())
        .filter(r -> markable == null || markable.contains(qs.get(r.getQuestionId()).subjectId()))
        .toList();
    if (rows.isEmpty()) return List.of();

    Map<Long, AttemptEntity> atts = attempts.findAllById(rows.stream().map(AttemptAnswerEntity::getAttemptId).collect(Collectors.toSet()))
        .stream().filter(AttemptEntity::isSubmitted)
        .collect(Collectors.toMap(AttemptEntity::getId, Function.identity()));
    Map<Long, TestSnapshot> ts = tests.byIds(atts.values().stream().map(AttemptEntity::getTestId).collect(Collectors.toSet()));
    Map<Long, AcademicLookup.StudentInfo> students = academic.students(atts.values().stream().map(AttemptEntity::getStudentId).collect(Collectors.toSet()));

    return rows.stream()
        .filter(r -> atts.containsKey(r.getAttemptId()))
        .map(r -> {
          AttemptEntity a = atts.get(r.getAttemptId());
          return item(r, a, ts.get(a.getTestId()), qs.get(r.getQuestionId()), students.get(a.getStudentId()));
        })
        .sorted(Comparator.comparing(EvaluationItem::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder())))
        .toList();
  }

  @Transactional
  public EvaluationItem award(Long attemptId, Long questionId, double marks, String remark) {
    AttemptEntity a = attempts.lockById(attemptId).orElseThrow(() -> Exceptions.notFound("Attempt", attemptId));
    if (!a.isSubmitted()) throw new BusinessRuleException("This attempt hasn't been submitted yet.");
    AttemptAnswerEntity row = answers.findByAttemptIdAndQuestionId(attemptId, questionId)
        .orElseThrow(() -> Exceptions.notFound("Answer", questionId));
    QuestionSnapshot q = questions.byIds(List.of(questionId)).get(questionId);
    if (q == null || !q.type().isManual()) {
      throw new BusinessRuleException("Only short and long answers are marked by hand.");
    }
    Set<Long> markable = access.markableSubjects();
    if (markable != null && !markable.contains(q.subjectId())) {
      throw new ForbiddenOperationException("You can only mark answers in the subjects assigned to you.");
    }
    if (!Answer.isAnswered(row.answerValue())) {
      throw new BusinessRuleException("The student left this question blank; there is nothing to mark.");
    }
    if (marks < 0 || marks > q.marks()) {
      throw new BusinessRuleException("Marks must be between 0 and " + q.marks() + ".");
    }
    AuthenticatedUser me = CurrentUser.get();
    row.setManualMarks(Numbers.round2(marks));
    row.setEvaluatorRemark(Text.clean(remark));
    row.setEvaluatedByUserId(me.userId());
    row.setEvaluatedByName(me.fullName());
    row.setEvaluatedAt(clock.instant());
    scoring.score(a);
    TestSnapshot test = tests.require(a.getTestId());
    return item(row, a, test, q, academic.requireStudent(a.getStudentId()));
  }

  private static EvaluationItem item(
      AttemptAnswerEntity r, AttemptEntity a, TestSnapshot t, QuestionSnapshot q, AcademicLookup.StudentInfo s) {
    Answer ans = r.answerValue();
    return new EvaluationItem()
        .attemptId(a.getId())
        .testId(a.getTestId())
        .testTitle(t == null ? null : t.title())
        .studentId(a.getStudentId())
        .studentName(s == null ? null : s.name())
        .rollNo(s == null ? null : s.rollNo())
        .section(s == null ? null : s.section())
        .questionId(q.id())
        .subjectId(q.subjectId())
        .questionType(QuestionType.valueOf(q.type().name()))
        .questionText(q.text())
        .modelAnswer(q.answerText())
        .studentAnswer(ans == null ? null : ans.text())
        .maxMarks(q.marks())
        .awardedMarks(r.getManualMarks())
        .remark(r.getEvaluatorRemark())
        .evaluated(r.getManualMarks() != null)
        .evaluatedBy(r.getEvaluatedByName())
        .evaluatedAt(Times.toOffset(r.getEvaluatedAt()))
        .submittedAt(Times.toOffset(a.getSubmittedAt()));
  }
}
