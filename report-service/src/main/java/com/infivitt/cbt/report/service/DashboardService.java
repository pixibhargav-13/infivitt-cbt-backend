package com.infivitt.cbt.report.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.academic.model.BoardResponse;
import com.infivitt.cbt.academic.service.BoardService;
import com.infivitt.cbt.api.report.model.AdminDashboard;
import com.infivitt.cbt.api.report.model.BoardStat;
import com.infivitt.cbt.api.report.model.ClassSectionAverage;
import com.infivitt.cbt.api.report.model.ResultsOverview;
import com.infivitt.cbt.api.report.model.StatusCounts;
import com.infivitt.cbt.api.report.model.SubjectQuestionCount;
import com.infivitt.cbt.api.report.model.TeacherDashboard;
import com.infivitt.cbt.api.report.model.TestResultSummary;
import com.infivitt.cbt.api.report.model.Topper;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.domain.Ranking;
import com.infivitt.cbt.exam.service.AttemptQueries;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

  private static final int TOPPERS = 10;
  private static final int RECENT = 5;

  private final TestLookup tests;
  private final QuestionLookup questions;
  private final AcademicLookup academic;
  private final BoardService boards;
  private final AttemptQueries attempts;
  private final Clock clock;

  public AdminDashboard admin() {
    Instant now = clock.instant();
    List<TestSnapshot> all = tests.all(null);
    List<BoardResponse> boardList = boards.list();
    List<AcademicLookup.ClassInfo> classes = academic.allClasses();

    Map<Long, Long> perSubject = questions.countPerSubject();
    Map<Long, AcademicLookup.SubjectInfo> subjects = academic.subjects(perSubject.keySet());
    List<SubjectQuestionCount> bySubject = perSubject.entrySet().stream()
        .filter(e -> subjects.containsKey(e.getKey()) && !subjects.get(e.getKey()).deleted() && e.getValue() > 0)
        .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
        .map(e -> {
          AcademicLookup.SubjectInfo s = subjects.get(e.getKey());
          return new SubjectQuestionCount().subjectId(s.id()).name(s.name()).classId(s.classId()).color(s.color())
              .count(e.getValue().intValue());
        })
        .toList();

    List<TestSnapshot> recent = all.stream()
        .filter(t -> t.published() && !t.startAt().isAfter(now))
        .sorted(Comparator.comparing(TestSnapshot::endAt).reversed())
        .limit(RECENT)
        .toList();

    return new AdminDashboard()
        .students((int) academic.studentCount())
        .activeStudents((int) academic.enabledStudentCount())
        .teachers((int) academic.activeTeacherCount())
        .classes(classes.size())
        .boards(boardList.size())
        .subjects((int) academic.subjectCount())
        .questions((int) questions.activeCount())
        .tests(statusCounts(all, now))
        .boardStats(boardList.stream()
            .map(b -> new BoardStat().boardId(b.getId()).code(b.getCode()).name(b.getName()).color(b.getColor())
                .classes(b.getClassCount()).students(b.getStudentCount()))
            .toList())
        .questionsBySubject(bySubject)
        .recentTests(summaries(recent, now));
  }

  public TeacherDashboard teacher() {
    Long teacherId = CurrentUser.requireTeacherId();
    Instant now = clock.instant();
    Set<Long> mySubjects = academic.teacherSubjectIds(teacherId);
    List<TestSnapshot> mine = tests.all(null).stream().filter(t -> teacherId.equals(t.createdByTeacherId())).toList();

    List<Long> pendingQ = attempts.pendingQuestionIds();
    Map<Long, QuestionSnapshot> pq = questions.byIds(Set.copyOf(pendingQ));
    long pending = pendingQ.stream().filter(id -> pq.containsKey(id) && mySubjects.contains(pq.get(id).subjectId())).count();

    List<TestSnapshot> upcoming = mine.stream()
        .filter(t -> {
          TestSnapshot.Status s = t.status(now);
          return s == TestSnapshot.Status.SCHEDULED || s == TestSnapshot.Status.LIVE;
        })
        .sorted(Comparator.comparing(TestSnapshot::startAt))
        .toList();
    List<TestSnapshot> recent = mine.stream()
        .filter(t -> t.status(now) == TestSnapshot.Status.COMPLETED)
        .sorted(Comparator.comparing(TestSnapshot::endAt).reversed())
        .limit(RECENT)
        .toList();

    return new TeacherDashboard()
        .teacherId(teacherId)
        .questionsInMySubjects((int) questions.countInSubjects(mySubjects))
        .myQuestions((int) questions.countByTeacher(teacherId))
        .myTests(statusCounts(mine, now))
        .pendingEvaluation((int) pending)
        .upcoming(summaries(upcoming, now))
        .recent(summaries(recent, now));
  }

  public ResultsOverview overview(Long classId) {
    Instant now = clock.instant();
    List<TestSnapshot> list = tests.all(classId).stream().filter(TestSnapshot::published).toList();
    List<AttemptEntity> submitted = attempts.submittedByTests(list.stream().map(TestSnapshot::id).toList());
    Map<Long, AcademicLookup.StudentInfo> students =
        academic.students(submitted.stream().map(AttemptEntity::getStudentId).collect(Collectors.toSet()));
    Map<Long, AcademicLookup.ClassInfo> classes = academic.classes(
        students.values().stream().map(AcademicLookup.StudentInfo::classId).collect(Collectors.toSet()));

    // Toppers: best average across the tests they sat.
    Map<Long, double[]> perStudent = new HashMap<>(); // sum, n
    Map<String, double[]> perSection = new LinkedHashMap<>(); // sum, n
    for (AttemptEntity a : submitted) {
      double[] s = perStudent.computeIfAbsent(a.getStudentId(), k -> new double[2]);
      s[0] += a.getPercent();
      s[1]++;
      AcademicLookup.StudentInfo st = students.get(a.getStudentId());
      if (st != null) {
        double[] sec = perSection.computeIfAbsent(st.classId() + "|" + st.section(), k -> new double[2]);
        sec[0] += a.getPercent();
        sec[1]++;
      }
    }
    List<Topper> toppers = perStudent.entrySet().stream()
        .filter(e -> students.containsKey(e.getKey()) && !students.get(e.getKey()).deleted())
        .sorted(Comparator.comparingDouble((Map.Entry<Long, double[]> e) -> e.getValue()[0] / e.getValue()[1]).reversed())
        .limit(TOPPERS)
        .map(e -> {
          AcademicLookup.StudentInfo st = students.get(e.getKey());
          return new Topper().studentId(st.id()).name(st.name()).rollNo(st.rollNo()).classId(st.classId()).section(st.section())
              .avgPercent(Numbers.round2(e.getValue()[0] / e.getValue()[1])).tests((int) e.getValue()[1]);
        })
        .toList();
    List<ClassSectionAverage> sectionAverages = perSection.entrySet().stream()
        .map(e -> {
          String[] k = e.getKey().split("\\|", 2);
          Long cid = Long.valueOf(k[0]);
          AcademicLookup.ClassInfo ci = classes.get(cid);
          return new ClassSectionAverage().classId(cid).className(ci == null ? null : ci.displayName()).section(k[1])
              .avgPercent((double) Math.round(e.getValue()[0] / e.getValue()[1])).attempts((int) e.getValue()[1]);
        })
        .sorted(Comparator.comparing(ClassSectionAverage::getClassName, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(ClassSectionAverage::getSection))
        .toList();

    return new ResultsOverview()
        .tests(summaries(list, now, submitted))
        .toppers(toppers)
        .sectionAverages(sectionAverages);
  }

  // ---- helpers ------------------------------------------------------------------------------

  private List<TestResultSummary> summaries(List<TestSnapshot> list, Instant now) {
    return summaries(list, now, attempts.submittedByTests(list.stream().map(TestSnapshot::id).toList()));
  }

  private List<TestResultSummary> summaries(List<TestSnapshot> list, Instant now, List<AttemptEntity> submitted) {
    Map<Long, List<AttemptEntity>> byTest = submitted.stream().collect(Collectors.groupingBy(AttemptEntity::getTestId));
    Map<Long, AcademicLookup.ClassInfo> classes = academic.classes(list.stream().map(TestSnapshot::classId).collect(Collectors.toSet()));
    List<TestResultSummary> out = new ArrayList<>();
    for (TestSnapshot t : list) {
      List<AttemptEntity> mine = byTest.getOrDefault(t.id(), List.of());
      Ranking.ClassFigures f = Ranking.figures(mine);
      AcademicLookup.ClassInfo c = classes.get(t.classId());
      out.add(new TestResultSummary()
          .testId(t.id())
          .title(t.title())
          .type(t.typeLabel())
          .classId(t.classId())
          .className(c == null ? null : c.displayName())
          .status(ReportService.capitalized(t.status(now).name()))
          .startAt(Times.toOffset(t.startAt()))
          .endAt(Times.toOffset(t.endAt()))
          .appeared(mine.size())
          .eligible((int) academic.eligibleCount(t.classId(), t.targetSections()))
          .avg(f.average())
          .highest(f.highest())
          .passRate(f.passRate())
          .pendingEval(mine.stream().mapToInt(AttemptEntity::getPendingCount).sum()));
    }
    return out;
  }

  private static StatusCounts statusCounts(List<TestSnapshot> list, Instant now) {
    Map<TestSnapshot.Status, Long> c = list.stream()
        .collect(Collectors.groupingBy(t -> t.status(now), Collectors.counting()));
    return new StatusCounts()
        .draft(c.getOrDefault(TestSnapshot.Status.DRAFT, 0L).intValue())
        .scheduled(c.getOrDefault(TestSnapshot.Status.SCHEDULED, 0L).intValue())
        .live(c.getOrDefault(TestSnapshot.Status.LIVE, 0L).intValue())
        .completed(c.getOrDefault(TestSnapshot.Status.COMPLETED, 0L).intValue());
  }
}
