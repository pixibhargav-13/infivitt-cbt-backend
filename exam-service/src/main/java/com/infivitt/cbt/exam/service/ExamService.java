package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.exam.model.AnswerSaveItem;
import com.infivitt.cbt.api.exam.model.AnswerState;
import com.infivitt.cbt.api.exam.model.AttemptState;
import com.infivitt.cbt.api.exam.model.ExamSession;
import com.infivitt.cbt.api.exam.model.ExamSettings;
import com.infivitt.cbt.api.exam.model.ProctorEventResponse;
import com.infivitt.cbt.api.exam.model.ProctorEventType;
import com.infivitt.cbt.api.exam.model.QStatus;
import com.infivitt.cbt.api.exam.model.SaveAnswersResponse;
import com.infivitt.cbt.api.exam.model.StudentTestCard;
import com.infivitt.cbt.api.exam.model.SubmitAttemptResponse;
import com.infivitt.cbt.api.exam.model.TestStatus;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptAnswerRepository;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.db.AttemptRepository;
import com.infivitt.cbt.exam.domain.Answer;
import com.infivitt.cbt.exam.domain.PaletteStatus;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The live exam. Every rule that matters for fairness is enforced here, not in the browser: who may
 * sit the test, when, for how long, how many tab switches, and what an answer may contain.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamService {

  public static final String REASON_TIME_UP = "Time is up";
  public static final String REASON_TAB_LIMIT = "Tab-switch limit reached";
  public static final String REASON_SUBMITTED = "Submitted";

  private static final int MAX_DELTA_SEC = 3600;

  private final AttemptRepository attempts;
  private final AttemptAnswerRepository answers;
  private final TestLookup tests;
  private final QuestionLookup questions;
  private final AcademicLookup academic;
  private final ScoringService scoring;
  private final ExamProperties properties;
  private final PlatformTransactionManager transactionManager;
  private final Clock clock;

  // ---- the student's tests --------------------------------------------------------------------

  @Transactional(readOnly = true)
  public List<StudentTestCard> listMyTests() {
    AcademicLookup.StudentInfo me = currentStudent();
    List<TestSnapshot> list = tests.publishedFor(me.classId(), me.section());
    Map<Long, AttemptEntity> mine = attempts.findByStudentId(me.id()).stream()
        .collect(Collectors.toMap(AttemptEntity::getTestId, Function.identity()));
    Map<Long, QuestionSnapshot> qs = questions.byIds(list.stream().flatMap(t -> t.allQuestionIds().stream()).collect(Collectors.toSet()));
    Map<Long, AcademicLookup.SubjectInfo> subjects = academic.subjects(
        list.stream().flatMap(t -> t.subjectIds().stream()).collect(Collectors.toSet()));
    Instant now = clock.instant();
    return list.stream().map(t -> card(t, mine.get(t.id()), qs, subjects, now)).toList();
  }

  @Transactional(readOnly = true)
  public StudentTestCard getMyTest(Long testId) {
    AcademicLookup.StudentInfo me = currentStudent();
    TestSnapshot t = visibleTest(testId, me);
    AttemptEntity a = attempts.findByTestIdAndStudentId(testId, me.id()).orElse(null);
    return card(t, a, questions.byIds(t.allQuestionIds()), academic.subjects(t.subjectIds()), clock.instant());
  }

  // ---- start / resume -------------------------------------------------------------------------

  /**
   * Starts or resumes. Two tabs pressing "Start" at once race on the (test, student) unique key;
   * the loser retries and resumes the winner's attempt instead of failing.
   */
  public ExamSession start(Long testId, String ip, String userAgent) {
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    try {
      return tx.execute(s -> startInTx(testId, ip, userAgent));
    } catch (DataIntegrityViolationException race) {
      return tx.execute(s -> startInTx(testId, ip, userAgent));
    }
  }

  private ExamSession startInTx(Long testId, String ip, String userAgent) {
    AcademicLookup.StudentInfo me = currentStudent();
    TestSnapshot test = visibleTest(testId, me);
    Instant now = clock.instant();
    AttemptEntity existing = attempts.findByTestIdAndStudentId(testId, me.id()).orElse(null);
    if (existing != null) {
      if (existing.isSubmitted()) throw new BusinessRuleException("You have already submitted this test.");
      AttemptEntity locked = lock(existing.getId());
      closeIfExpired(locked, test, now);
      return session(locked, test);
    }
    TestSnapshot.Status status = test.status(now);
    if (status == TestSnapshot.Status.SCHEDULED) throw new BusinessRuleException("This test hasn't started yet.");
    if (status != TestSnapshot.Status.LIVE) throw new BusinessRuleException("This test is closed.");

    AttemptEntity a = new AttemptEntity();
    a.setTestId(testId);
    a.setStudentId(me.id());
    a.setStartedAt(now);
    Instant byDuration = now.plus(Duration.ofMinutes(test.durationMin()));
    a.setDeadlineAt(byDuration.isBefore(test.endAt()) ? byDuration : test.endAt());
    a.setIp(Text.truncate(ip, 64));
    a.setUserAgent(Text.truncate(userAgent, 500));
    attempts.saveAndFlush(a);

    List<AttemptAnswerEntity> rows = new ArrayList<>();
    for (Long qid : test.allQuestionIds()) {
      AttemptAnswerEntity row = new AttemptAnswerEntity();
      row.setAttemptId(a.getId());
      row.setQuestionId(qid);
      row.setStatus(PaletteStatus.NOT_VISITED);
      rows.add(row);
    }
    answers.saveAll(rows);
    log.info("Student {} started test {} (attempt {})", me.id(), testId, a.getId());
    return session(a, test);
  }

  @Transactional
  public ExamSession getSession(Long attemptId) {
    AttemptEntity a = lock(ownAttempt(attemptId).getId());
    TestSnapshot test = tests.require(a.getTestId());
    closeIfExpired(a, test, clock.instant());
    return session(a, test);
  }

  // ---- autosave -------------------------------------------------------------------------------

  @Transactional
  public SaveAnswersResponse save(Long attemptId, List<AnswerSaveItem> items) {
    AttemptEntity a = lock(ownAttempt(attemptId).getId());
    TestSnapshot test = tests.require(a.getTestId());
    Instant now = clock.instant();
    if (!a.isSubmitted() && !closeIfExpired(a, test, now)) {
      apply(a, test, items);
    }
    return new SaveAnswersResponse()
        .savedAt(Times.toOffset(now))
        .remainingSeconds(remaining(a, now))
        .submitted(a.isSubmitted());
  }

  // ---- proctoring -----------------------------------------------------------------------------

  @Transactional
  public ProctorEventResponse proctorEvent(Long attemptId, ProctorEventType type) {
    AttemptEntity a = lock(ownAttempt(attemptId).getId());
    TestSnapshot test = tests.require(a.getTestId());
    if (!a.isSubmitted() && !closeIfExpired(a, test, clock.instant())) {
      if (type == ProctorEventType.TAB_SWITCH) {
        a.setTabSwitches(a.getTabSwitches() + 1);
        int limit = test.settings().tabSwitchLimit();
        if (limit > 0 && a.getTabSwitches() >= limit) {
          finish(a, test, REASON_TAB_LIMIT, clock.instant());
          log.info("Attempt {} auto-submitted: tab-switch limit {} reached", a.getId(), limit);
        }
      } else if (type == ProctorEventType.FULLSCREEN_EXIT) {
        a.setFullscreenExits(a.getFullscreenExits() + 1);
      }
    }
    return new ProctorEventResponse()
        .tabSwitches(a.getTabSwitches())
        .tabSwitchLimit(test.settings().tabSwitchLimit())
        .submitted(a.isSubmitted());
  }

  // ---- submit ---------------------------------------------------------------------------------

  /** Idempotent: submitting twice returns the first submission. */
  @Transactional
  public SubmitAttemptResponse submit(Long attemptId, String reason, List<AnswerSaveItem> lastItems) {
    AttemptEntity a = lock(ownAttempt(attemptId).getId());
    TestSnapshot test = tests.require(a.getTestId());
    Instant now = clock.instant();
    if (!a.isSubmitted() && !closeIfExpired(a, test, now)) {
      if (lastItems != null && !lastItems.isEmpty()) apply(a, test, lastItems);
      String r = Text.clean(reason);
      finish(a, test, r == null ? REASON_SUBMITTED : Text.truncate(r, 255), now);
    }
    return new SubmitAttemptResponse()
        .attemptId(a.getId())
        .submittedAt(Times.toOffset(a.getSubmittedAt()))
        .submitReason(a.getSubmitReason())
        .resultVisible(test.settings().showResult());
  }

  /**
   * Closes attempts whose time ran out without a submit - the student closed the tab, lost power
   * or walked away. Without this their answers would never be scored.
   */
  @Scheduled(fixedDelayString = "${app.exam.sweep-interval-ms:30000}", initialDelay = 20_000)
  public void sweepExpired() {
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    int closed;
    do {
      Integer n = tx.execute(s -> {
        Instant now = clock.instant();
        List<Long> ids = attempts.lockExpiredOpenIds(now.minusSeconds(properties.getGraceSeconds()), properties.getSweepBatchSize());
        Map<Long, TestSnapshot> cache = new HashMap<>();
        for (Long id : ids) {
          AttemptEntity a = attempts.findById(id).orElseThrow();
          TestSnapshot test = cache.computeIfAbsent(a.getTestId(), tests::require);
          finish(a, test, REASON_TIME_UP, a.getDeadlineAt());
        }
        return ids.size();
      });
      closed = n == null ? 0 : n;
      if (closed > 0) log.info("Auto-submitted {} expired attempt(s)", closed);
    } while (closed >= properties.getSweepBatchSize());
  }

  // ---- internals ------------------------------------------------------------------------------

  private void apply(AttemptEntity a, TestSnapshot test, List<AnswerSaveItem> items) {
    Map<Long, AttemptAnswerEntity> rows = answers.findByAttemptId(a.getId()).stream()
        .collect(Collectors.toMap(AttemptAnswerEntity::getQuestionId, Function.identity()));
    Set<Long> ids = items.stream().map(AnswerSaveItem::getQuestionId).collect(Collectors.toSet());
    Map<Long, QuestionSnapshot> qs = questions.byIds(ids);
    for (AnswerSaveItem item : items) {
      AttemptAnswerEntity row = rows.get(item.getQuestionId());
      QuestionSnapshot q = qs.get(item.getQuestionId());
      if (row == null || q == null) {
        throw new BusinessRuleException("Question " + item.getQuestionId() + " is not part of this test.");
      }
      if (Boolean.TRUE.equals(item.getClear())) {
        row.answerValue(null);
      } else if (item.getAnswer() != null) {
        row.answerValue(PaperView.toCanonical(a.getId(), q, item.getAnswer()));
      }
      boolean answered = Answer.isAnswered(row.answerValue());
      PaletteStatus status = item.getStatus() != null
          ? PaletteStatus.fromWire(item.getStatus().getValue())
          : answered ? PaletteStatus.ANSWERED : PaletteStatus.NOT_ANSWERED;
      // The palette must not claim "answered" for an empty answer, or vice versa.
      if (answered && status == PaletteStatus.NOT_ANSWERED) status = PaletteStatus.ANSWERED;
      if (!answered && status == PaletteStatus.ANSWERED) status = PaletteStatus.NOT_ANSWERED;
      if (!answered && status == PaletteStatus.ANSWERED_MARKED) status = PaletteStatus.MARKED;
      row.setStatus(status);
      if (item.getTimeSpentDeltaSec() != null && item.getTimeSpentDeltaSec() > 0) {
        row.setTimeSpentSec(row.getTimeSpentSec() + Math.min(item.getTimeSpentDeltaSec(), MAX_DELTA_SEC));
      }
    }
  }

  /** Submits and scores if the deadline (plus grace) has passed. Returns whether it closed it. */
  private boolean closeIfExpired(AttemptEntity a, TestSnapshot test, Instant now) {
    if (a.isSubmitted()) return true;
    if (now.isAfter(a.getDeadlineAt().plusSeconds(properties.getGraceSeconds()))) {
      finish(a, test, REASON_TIME_UP, a.getDeadlineAt());
      return true;
    }
    return false;
  }

  private void finish(AttemptEntity a, TestSnapshot test, String reason, Instant at) {
    // Never record a submission later than the deadline: time taken can't exceed what was allowed.
    a.setSubmittedAt(at.isAfter(a.getDeadlineAt()) ? a.getDeadlineAt() : at);
    a.setSubmitReason(reason);
    scoring.score(a, test, questions.byIds(test.allQuestionIds()), answers.findByAttemptId(a.getId()));
  }

  private ExamSession session(AttemptEntity a, TestSnapshot test) {
    Instant now = clock.instant();
    Map<Long, QuestionSnapshot> qs = questions.byIds(test.allQuestionIds());
    Map<Long, String> subjectNames = academic.subjects(test.subjectIds()).values().stream()
        .collect(Collectors.toMap(AcademicLookup.SubjectInfo::id, AcademicLookup.SubjectInfo::name));
    List<AnswerState> states = answers.findByAttemptId(a.getId()).stream()
        .map(row -> new AnswerState()
            .questionId(row.getQuestionId())
            .answer(PaperView.toDisplay(a.getId(), qs.get(row.getQuestionId()), row.answerValue()))
            .status(QStatus.fromValue(row.getStatus().wire()))
            .timeSpentSec(row.getTimeSpentSec()))
        .toList();
    double total = test.allQuestionIds().stream().mapToDouble(id -> qs.containsKey(id) ? qs.get(id).marks() : 0).sum();
    return new ExamSession()
        .attemptId(a.getId())
        .testId(test.id())
        .title(test.title())
        .instructions(test.instructions())
        .durationMin(test.durationMin())
        .startedAt(Times.toOffset(a.getStartedAt()))
        .deadlineAt(Times.toOffset(a.getDeadlineAt()))
        .serverTime(Times.toOffset(now))
        .remainingSeconds(remaining(a, now))
        .tabSwitches(a.getTabSwitches())
        .settings(settings(test.settings()))
        .submitted(a.isSubmitted())
        .submittedAt(Times.toOffset(a.getSubmittedAt()))
        .totalMarks(Numbers.round2(total))
        .sections(PaperView.build(a.getId(), test, qs, subjectNames))
        .answers(states);
  }

  private StudentTestCard card(
      TestSnapshot t, AttemptEntity a, Map<Long, QuestionSnapshot> qs, Map<Long, AcademicLookup.SubjectInfo> subjects, Instant now) {
    double total = t.allQuestionIds().stream().mapToDouble(id -> qs.containsKey(id) ? qs.get(id).marks() : 0).sum();
    AttemptState state = a == null ? AttemptState.NOT_STARTED : a.isSubmitted() ? AttemptState.SUBMITTED : AttemptState.IN_PROGRESS;
    StudentTestCard c = new StudentTestCard()
        .testId(t.id())
        .title(t.title())
        .type(t.typeLabel())
        .classId(t.classId())
        .semester(t.semester())
        .subjects(t.subjectIds().stream().map(subjects::get).filter(java.util.Objects::nonNull).map(AcademicLookup.SubjectInfo::name).toList())
        .durationMin(t.durationMin())
        .startAt(Times.toOffset(t.startAt()))
        .endAt(Times.toOffset(t.endAt()))
        .status(TestStatus.fromValue(capitalized(t.status(now).name())))
        .totalMarks(Numbers.round2(total))
        .questionCount(t.allQuestionIds().size())
        .instructions(t.instructions())
        .settings(settings(t.settings()))
        .attemptState(state)
        .attemptId(a == null ? null : a.getId())
        .submittedAt(a == null ? null : Times.toOffset(a.getSubmittedAt()))
        .sections(t.sections().stream()
            .map(sec -> new com.infivitt.cbt.api.exam.model.StudentTestSection()
                .id(sec.id())
                .title(sec.title())
                .subjectId(sec.subjectId())
                .questions(sec.questionIds().stream()
                    .map(qs::get)
                    .filter(java.util.Objects::nonNull)
                    // Paper pattern only: type and marks, never the question or its key.
                    .map(q -> new com.infivitt.cbt.api.exam.model.QuestionStub()
                        .id(q.id())
                        .type(com.infivitt.cbt.api.exam.model.QuestionType.valueOf(q.type().name()))
                        .subjectId(q.subjectId())
                        .chapterId(q.chapterId())
                        .marks(q.marks())
                        .negative(t.settings().negativeMarking() ? q.negative() : 0.0))
                    .toList()))
            .toList());
    if (a != null && a.isSubmitted() && t.settings().showResult()) {
      c.score(a.getScore()).percent(a.getPercent()).pendingEvaluation(a.getPendingCount());
    }
    return c;
  }

  static ExamSettings settings(TestSnapshot.Settings s) {
    return new ExamSettings()
        .shuffleQuestions(s.shuffleQuestions())
        .shuffleOptions(s.shuffleOptions())
        .negativeMarking(s.negativeMarking())
        .showResult(s.showResult())
        .allowSolutions(s.allowSolutions())
        .fullscreen(s.fullscreen())
        .tabSwitchLimit(s.tabSwitchLimit())
        .calculator(s.calculator());
  }

  private static long remaining(AttemptEntity a, Instant now) {
    if (a.isSubmitted()) return 0;
    return Math.max(0, Duration.between(now, a.getDeadlineAt()).getSeconds());
  }

  /** A published test for the student's own class and section; anything else is "not found". */
  private TestSnapshot visibleTest(Long testId, AcademicLookup.StudentInfo me) {
    TestSnapshot t;
    try {
      t = tests.require(testId);
    } catch (NotFoundException e) {
      throw Exceptions.notFound("Test", testId);
    }
    if (!t.published() || !t.classId().equals(me.classId()) || !t.targetSections().contains(me.section())) {
      throw Exceptions.notFound("Test", testId);
    }
    return t;
  }

  private AcademicLookup.StudentInfo currentStudent() {
    AcademicLookup.StudentInfo s = academic.requireStudent(CurrentUser.requireStudentId());
    if (!s.active()) throw new BusinessRuleException("Your account is inactive. Contact the school office.");
    return s;
  }

  private AttemptEntity ownAttempt(Long attemptId) {
    Long studentId = CurrentUser.requireStudentId();
    AttemptEntity a = attempts.findById(attemptId).orElseThrow(() -> Exceptions.notFound("Attempt", attemptId));
    if (!a.getStudentId().equals(studentId)) throw Exceptions.notFound("Attempt", attemptId);
    return a;
  }

  private AttemptEntity lock(Long attemptId) {
    return attempts.lockById(attemptId).orElseThrow(() -> Exceptions.notFound("Attempt", attemptId));
  }

  private static String capitalized(String s) {
    return s.charAt(0) + s.substring(1).toLowerCase();
  }
}
