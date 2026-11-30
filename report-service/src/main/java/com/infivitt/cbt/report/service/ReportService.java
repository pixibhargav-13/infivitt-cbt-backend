package com.infivitt.cbt.report.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.report.model.Bucket;
import com.infivitt.cbt.api.report.model.QuestionStat;
import com.infivitt.cbt.api.report.model.ReportRow;
import com.infivitt.cbt.api.report.model.RowSectionScore;
import com.infivitt.cbt.api.report.model.SectionAverage;
import com.infivitt.cbt.api.report.model.TestReport;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.domain.Grades;
import com.infivitt.cbt.exam.domain.Ranking;
import com.infivitt.cbt.exam.domain.Verdict;
import com.infivitt.cbt.exam.service.AttemptQueries;
import com.infivitt.cbt.exam.service.ExamAccess;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

  private static final int[] BUCKETS = {0, 20, 40, 60, 80};

  private final TestLookup tests;
  private final QuestionLookup questions;
  private final AcademicLookup academic;
  private final AttemptQueries attempts;
  private final ExamAccess access;
  private final Clock clock;

  public TestReport report(Long testId) {
    TestSnapshot test = tests.require(testId);
    access.requireStaffView(test);
    Map<Long, QuestionSnapshot> qs = questions.byIds(test.allQuestionIds());

    List<AttemptEntity> all = attempts.byTests(List.of(testId));
    List<AttemptEntity> sorted = Ranking.sorted(all.stream().filter(AttemptEntity::isSubmitted).toList());
    long inProgress = all.size() - sorted.size();
    Ranking.ClassFigures fig = Ranking.figures(sorted);

    Map<Long, List<AttemptAnswerEntity>> answersByAttempt = attempts.answersOf(sorted.stream().map(AttemptEntity::getId).toList())
        .stream().collect(Collectors.groupingBy(AttemptAnswerEntity::getAttemptId));
    Map<Long, AcademicLookup.StudentInfo> students = academic.students(sorted.stream().map(AttemptEntity::getStudentId).toList());

    // Section totals and per-attempt section scores.
    Map<Long, Double> sectionTotal = new HashMap<>();
    Map<Long, Long> sectionOf = new HashMap<>();
    for (TestSnapshot.Section s : test.sections()) {
      double t = 0;
      for (Long qid : s.questionIds()) {
        sectionOf.put(qid, s.id());
        t += qs.containsKey(qid) ? qs.get(qid).marks() : 0;
      }
      sectionTotal.put(s.id(), t);
    }
    double paperTotal = sectionTotal.values().stream().mapToDouble(Double::doubleValue).sum();

    List<ReportRow> rows = new ArrayList<>();
    Map<Long, Double> sectionPctSum = new HashMap<>();
    int rank = 1;
    for (AttemptEntity a : sorted) {
      Map<Long, Double> secScore = new HashMap<>();
      for (AttemptAnswerEntity ans : answersByAttempt.getOrDefault(a.getId(), List.of())) {
        Long sid = sectionOf.get(ans.getQuestionId());
        if (sid != null) secScore.merge(sid, ans.getAwarded(), Double::sum);
      }
      List<RowSectionScore> secs = new ArrayList<>();
      for (TestSnapshot.Section s : test.sections()) {
        double sc = Numbers.round2(secScore.getOrDefault(s.id(), 0.0));
        double tot = sectionTotal.get(s.id());
        secs.add(new RowSectionScore().sectionId(s.id()).score(sc).total(tot));
        sectionPctSum.merge(s.id(), tot > 0 ? Math.max(0, sc) / tot : 0, Double::sum);
      }
      AcademicLookup.StudentInfo st = students.get(a.getStudentId());
      Grades.Grade g = Grades.of(a.getPercent());
      rows.add(new ReportRow()
          .rank(rank++)
          .attemptId(a.getId())
          .studentId(a.getStudentId())
          .studentName(st == null ? null : st.name())
          .rollNo(st == null ? null : st.rollNo())
          .section(st == null ? null : st.section())
          .score(a.getScore())
          .total(a.getTotal())
          .percent(a.getPercent())
          .grade(g.grade())
          .gradeColor(g.color())
          .correct(a.getCorrectCount())
          .wrong(a.getWrongCount())
          .partial(a.getPartialCount())
          .skipped(a.getSkippedCount())
          .pending(a.getPendingCount())
          .timeTakenSec(Math.max(0, Duration.between(a.getStartedAt(), a.getSubmittedAt()).getSeconds()))
          .tabSwitches(a.getTabSwitches())
          .submittedAt(Times.toOffset(a.getSubmittedAt()))
          .submitReason(a.getSubmitReason())
          .sections(secs));
    }

    int n = sorted.size();
    List<SectionAverage> sectionAverages = test.sections().stream()
        .map(s -> new SectionAverage().sectionId(s.id()).title(s.title()).subjectId(s.subjectId())
            .avgPercent(n == 0 ? 0.0 : (double) Math.round(sectionPctSum.getOrDefault(s.id(), 0.0) / n * 100)))
        .toList();

    List<Bucket> distribution = new ArrayList<>();
    for (int lo : BUCKETS) {
      int hi = lo == 80 ? 100 : lo + 19;
      long count = sorted.stream()
          .filter(a -> a.getPercent() >= lo && (lo == 80 ? a.getPercent() <= 100 : a.getPercent() < lo + 20))
          .count();
      distribution.add(new Bucket().label(lo + "-" + hi).count((int) count));
    }

    return new TestReport()
        .testId(test.id())
        .title(test.title())
        .status(capitalized(test.status(clock.instant()).name()))
        .classId(test.classId())
        .total(Numbers.round2(paperTotal))
        .avg(fig.average())
        .highest(fig.highest())
        .lowest(fig.lowest())
        .passRate(fig.passRate())
        .appeared(n)
        .eligible((int) academic.eligibleCount(test.classId(), test.targetSections()))
        .inProgress((int) inProgress)
        .pendingEval(sorted.stream().mapToInt(AttemptEntity::getPendingCount).sum())
        .distribution(distribution)
        .sectionAverages(sectionAverages)
        .rows(rows)
        .questionStats(questionStats(test, qs, answersByAttempt, n));
  }

  /** Merit list as CSV - the same columns the frontend's export used. */
  public String exportCsv(Long testId) {
    TestReport r = report(testId);
    StringBuilder sb = new StringBuilder("Rank,Roll,Name,Section,Score,Total,Percent,Grade\n");
    for (ReportRow row : r.getRows()) {
      sb.append(row.getRank()).append(',')
          .append(csv(row.getRollNo())).append(',')
          .append(csv(row.getStudentName())).append(',')
          .append(csv(row.getSection())).append(',')
          .append(row.getScore()).append(',')
          .append(row.getTotal()).append(',')
          .append(row.getPercent()).append(',')
          .append(row.getGrade()).append('\n');
    }
    return sb.toString();
  }

  private static List<QuestionStat> questionStats(
      TestSnapshot test, Map<Long, QuestionSnapshot> qs, Map<Long, List<AttemptAnswerEntity>> byAttempt, int n) {
    Map<Long, int[]> counts = new HashMap<>(); // correctOrPartial, wrong, skipped, pending
    Map<Long, Long> time = new HashMap<>();
    for (List<AttemptAnswerEntity> list : byAttempt.values()) {
      for (AttemptAnswerEntity a : list) {
        int[] c = counts.computeIfAbsent(a.getQuestionId(), k -> new int[4]);
        Verdict v = a.getVerdict() == null ? Verdict.SKIPPED : a.getVerdict();
        switch (v) {
          case CORRECT, PARTIAL -> c[0]++;
          case WRONG -> c[1]++;
          case SKIPPED -> c[2]++;
          case PENDING -> c[3]++;
        }
        time.merge(a.getQuestionId(), (long) a.getTimeSpentSec(), Long::sum);
      }
    }
    List<QuestionStat> out = new ArrayList<>();
    int number = 1;
    for (TestSnapshot.Section s : test.sections()) {
      for (Long qid : s.questionIds()) {
        QuestionSnapshot q = qs.get(qid);
        int[] c = counts.getOrDefault(qid, new int[4]);
        out.add(new QuestionStat()
            .questionId(qid)
            .number(number++)
            .sectionId(s.id())
            .type(q == null ? null : q.type().name())
            .difficulty(q == null ? null : q.difficulty())
            .chapterId(q == null ? null : q.chapterId())
            .text(q == null ? null : Text.truncate(q.text(), 200))
            .marks(q == null ? null : q.marks())
            .correctOrPartial(c[0])
            .wrong(c[1])
            .skipped(c[2])
            .pending(c[3])
            .correctPercent(n == 0 ? 0 : (int) Math.round(c[0] * 100.0 / n))
            .avgTimeSec(n == 0 ? 0 : (int) Math.round(time.getOrDefault(qid, 0L) / (double) n)));
      }
    }
    return out;
  }

  static String csv(String s) {
    if (s == null) return "";
    // Neutralise spreadsheet formulas (CSV injection) and quote when needed.
    String v = !s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
    return v.contains(",") || v.contains("\"") || v.contains("\n") ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
  }

  static String capitalized(String s) {
    return s.charAt(0) + s.substring(1).toLowerCase();
  }
}
