package com.infivitt.cbt.report.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.report.model.ChapterPerformance;
import com.infivitt.cbt.api.report.model.StudentAnalytics;
import com.infivitt.cbt.api.report.model.SubjectPerformance;
import com.infivitt.cbt.api.report.model.TrendPoint;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.domain.Grades;
import com.infivitt.cbt.exam.domain.Ranking;
import com.infivitt.cbt.exam.domain.Verdict;
import com.infivitt.cbt.exam.service.AttemptQueries;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Per-student performance across every submitted attempt - the frontend's useStudentAnalytics(). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {

  private final AttemptQueries attempts;
  private final TestLookup tests;
  private final QuestionLookup questions;
  private final AcademicLookup academic;

  public StudentAnalytics forStudent(Long studentId) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isStudent() && !studentId.equals(me.studentId())) {
      throw new ForbiddenOperationException("Students can only see their own performance.");
    }
    AcademicLookup.StudentInfo student = academic.requireStudent(studentId);
    List<AttemptEntity> mine = attempts.submittedByStudent(studentId);
    Map<Long, TestSnapshot> ts = tests.byIds(mine.stream().map(AttemptEntity::getTestId).toList());
    mine = mine.stream().filter(a -> ts.containsKey(a.getTestId())).toList();

    // A student whose test hides results must not learn their score through analytics either.
    if (me.isStudent()) mine = mine.stream().filter(a -> ts.get(a.getTestId()).settings().showResult()).toList();

    Map<Long, List<AttemptEntity>> classmates = attempts.submittedByTests(ts.keySet()).stream()
        .collect(Collectors.groupingBy(AttemptEntity::getTestId));

    List<TrendPoint> trend = new ArrayList<>();
    for (AttemptEntity a : mine) {
      TestSnapshot t = ts.get(a.getTestId());
      List<AttemptEntity> sorted = Ranking.sorted(classmates.getOrDefault(t.id(), List.of()));
      Ranking.Position pos = Ranking.position(sorted, a.getId());
      trend.add(new TrendPoint()
          .testId(t.id())
          .title(t.title())
          .label(label(t.title()))
          .type(t.typeLabel())
          .percent(a.getPercent())
          .classAvg(Ranking.figures(sorted).average())
          .grade(Grades.of(a.getPercent()).grade())
          .rank(pos == null ? null : pos.rank())
          .outOf(pos == null ? null : pos.outOf())
          .percentile(pos == null ? null : pos.percentile())
          .attemptId(a.getId())
          .score(a.getScore())
          .total(a.getTotal())
          .pending(a.getPendingCount())
          .submittedAt(Times.toOffset(a.getSubmittedAt())));
    }

    List<AttemptAnswerEntity> answers = attempts.answersOf(mine.stream().map(AttemptEntity::getId).toList());
    Map<Long, QuestionSnapshot> qs = questions.byIds(answers.stream().map(AttemptAnswerEntity::getQuestionId).collect(Collectors.toSet()));

    Map<Long, double[]> bySubject = new LinkedHashMap<>(); // got, max, n
    Map<Long, double[]> byChapter = new LinkedHashMap<>(); // right, n, subjectId
    long time = 0;
    int timeN = 0;
    for (AttemptAnswerEntity ans : answers) {
      QuestionSnapshot q = qs.get(ans.getQuestionId());
      if (q == null || ans.getVerdict() == null || ans.getVerdict() == Verdict.PENDING) continue;
      double[] s = bySubject.computeIfAbsent(q.subjectId(), k -> new double[3]);
      s[0] += Math.max(0, ans.getAwarded());
      s[1] += q.marks();
      s[2]++;
      double[] c = byChapter.computeIfAbsent(q.chapterId(), k -> new double[] {0, 0, q.subjectId()});
      c[0] += ans.getVerdict() == Verdict.CORRECT ? 1 : ans.getVerdict() == Verdict.PARTIAL ? 0.5 : 0;
      c[1]++;
      if (ans.getTimeSpentSec() > 0) {
        time += ans.getTimeSpentSec();
        timeN++;
      }
    }

    Map<Long, AcademicLookup.SubjectInfo> subjects = academic.subjects(bySubject.keySet());
    Map<Long, AcademicLookup.ChapterInfo> chapters = academic.chapters(byChapter.keySet());
    List<SubjectPerformance> subjectsOut = bySubject.entrySet().stream()
        .filter(e -> subjects.containsKey(e.getKey()))
        .map(e -> new SubjectPerformance()
            .subjectId(e.getKey())
            .name(subjects.get(e.getKey()).name())
            .color(subjects.get(e.getKey()).color())
            .pct(e.getValue()[1] > 0 ? (int) Math.round(e.getValue()[0] / e.getValue()[1] * 100) : 0)
            .n((int) e.getValue()[2]))
        .toList();
    List<ChapterPerformance> chaptersOut = byChapter.entrySet().stream()
        .map(e -> new ChapterPerformance()
            .chapterId(e.getKey())
            .subjectId((long) e.getValue()[2])
            .name(chapters.containsKey(e.getKey()) ? chapters.get(e.getKey()).name() : null)
            .pct((int) Math.round(e.getValue()[0] / e.getValue()[1] * 100))
            .n((int) e.getValue()[1]))
        .toList();

    double avg = mine.isEmpty() ? 0 : Numbers.round2(mine.stream().mapToDouble(AttemptEntity::getPercent).average().orElse(0));
    double best = mine.stream().mapToDouble(AttemptEntity::getPercent).max().orElse(0);
    return new StudentAnalytics()
        .studentId(studentId)
        .studentName(student.name())
        .testsTaken(mine.size())
        .avgPercent(avg)
        .bestPercent(best)
        .trend(trend)
        .subjects(subjectsOut)
        .chapters(chaptersOut)
        .avgTimeSec(timeN == 0 ? 0 : (int) Math.round((double) time / timeN));
  }

  /** "Unit Test 2 – Polynomials" -> "Unit Test 2", at most 16 characters (chart axis label). */
  static String label(String title) {
    String head = title.split("–")[0].trim();
    return head.length() > 16 ? head.substring(0, 16) : head;
  }
}
