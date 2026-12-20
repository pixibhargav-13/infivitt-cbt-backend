package com.infivitt.cbt.assessment.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.assessment.model.TestRequest;
import com.infivitt.cbt.api.assessment.model.TestResponse;
import com.infivitt.cbt.api.assessment.model.TestReviewStatus;
import com.infivitt.cbt.api.assessment.model.TestSectionDto;
import com.infivitt.cbt.api.assessment.model.TestSettings;
import com.infivitt.cbt.api.assessment.model.TestStatus;
import com.infivitt.cbt.assessment.db.TestEntity;
import com.infivitt.cbt.assessment.db.TestRepository;
import com.infivitt.cbt.assessment.db.TestSectionEntity;
import com.infivitt.cbt.assessment.domain.TestScoringChangedEvent;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.port.AttemptStatsPort;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.service.QuestionLookup;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TestService {

  private final TestRepository tests;
  private final AcademicLookup academic;
  private final QuestionLookup questions;
  private final ObjectProvider<AttemptStatsPort> attemptStats;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional(readOnly = true)
  public List<TestResponse> list(Long classId, TestStatus status, Boolean mine, TestReviewStatus review) {
    AuthenticatedUser me = CurrentUser.get();
    Instant now = clock.instant();
    List<TestEntity> list = tests.findAllWithSections(classId);
    if (me.isTeacher()) {
      Set<Long> mySubjects = academic.teacherSubjectIds(me.teacherId());
      boolean onlyMine = Boolean.TRUE.equals(mine);
      list = list.stream()
          .filter(t -> me.teacherId().equals(t.getCreatedByTeacherId())
              || (!onlyMine && t.getSections().stream().anyMatch(s -> mySubjects.contains(s.getSubjectId()))))
          .toList();
    } else if (Boolean.TRUE.equals(mine)) {
      list = list.stream().filter(t -> me.userId().equals(t.getCreatedByUserId())).toList();
    }
    if (review != null) {
      TestEntity.Review wanted = TestEntity.Review.valueOf(review.name());
      list = list.stream().filter(t -> t.getReviewStatus() == wanted).toList();
    }
    if (status != null) {
      list = list.stream()
          .filter(t -> TestMapper.status(TestSnapshot.statusOf(t.isPublished(), t.getStartAt(), t.getEndAt(), now)) == status)
          .toList();
    }
    return toResponses(list, now);
  }

  @Transactional(readOnly = true)
  public TestResponse get(Long id) {
    TestEntity t = require(id);
    checkReadable(t);
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  @Transactional
  public TestResponse create(TestRequest req) {
    AuthenticatedUser me = CurrentUser.get();
    TestEntity t = new TestEntity();
    t.setCreatedByTeacherId(me.isTeacher() ? me.teacherId() : null);
    t.setCreatedByUserId(me.userId());
    applyMetadata(t, req);
    applySections(t, req.getSections());
    if (Boolean.TRUE.equals(req.getPublish())) publishOrSubmit(t);
    tests.save(t);
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  @Transactional
  public TestResponse update(Long id, TestRequest req) {
    TestEntity t = require(id);
    checkWritable(t);
    boolean started = hasAttempts(id);
    if (started) {
      if (!t.getClassId().equals(req.getClassId())) {
        throw new BusinessRuleException("Students have already started this test, so its class can't change.");
      }
      if (!sameStructure(t, req.getSections())) {
        throw new BusinessRuleException(
            "Students have already started this test, so its questions are frozen. Duplicate it to make a new version.");
      }
    }
    boolean negativeBefore = t.isNegativeMarking();
    boolean wasLive = t.isPublished();
    applyMetadata(t, req);
    if (started) {
      renameSections(t, req.getSections());
    } else {
      applySections(t, req.getSections());
    }
    boolean publishAsked = Boolean.TRUE.equals(req.getPublish());
    if (CurrentUser.get().isAdmin()) {
      if (publishAsked || wasLive) publishOrSubmit(t);
    } else if (wasLive && started) {
      // Students are already writing it: it stays live, and its questions are frozen above.
      requirePublishable(t);
    } else if (wasLive) {
      // An approved paper that changes is a different paper: it comes off and is approved again.
      t.setPublished(false);
      t.setPublishedAt(null);
      publishOrSubmit(t);
    } else if (publishAsked || t.getReviewStatus() == TestEntity.Review.PENDING) {
      publishOrSubmit(t);
    }
    if (started && negativeBefore != t.isNegativeMarking()) {
      events.publishEvent(new TestScoringChangedEvent(t.getId()));
    }
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  @Transactional
  public TestResponse publish(Long id) {
    TestEntity t = require(id);
    checkWritable(t);
    publishOrSubmit(t);
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  /** Admin: the paper goes live, and the questions in it are approved with it. */
  @Transactional
  public TestResponse approve(Long id) {
    TestEntity t = require(id);
    if (t.getReviewStatus() != TestEntity.Review.PENDING) {
      throw new BusinessRuleException("This test is not waiting for approval.");
    }
    requirePublishable(t);
    goLive(t);
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  /** Admin: back to the teacher, with what to fix. */
  @Transactional
  public TestResponse reject(Long id, String note) {
    String reason = Text.clean(note);
    if (reason == null) throw new BusinessRuleException("Say what should be fixed.");
    TestEntity t = require(id);
    if (t.getReviewStatus() != TestEntity.Review.PENDING) {
      throw new BusinessRuleException("This test is not waiting for approval.");
    }
    t.setReviewStatus(TestEntity.Review.REJECTED);
    t.setReviewedAt(clock.instant());
    t.setReviewedByName(CurrentUser.get().fullName());
    t.setReviewNote(reason);
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  @Transactional
  public TestResponse unpublish(Long id) {
    TestEntity t = require(id);
    checkWritable(t);
    if (hasAttempts(id)) {
      throw new BusinessRuleException("Students have already started this test, so it can't go back to draft.");
    }
    t.setPublished(false);
    t.setPublishedAt(null);
    t.setReviewStatus(TestEntity.Review.NONE);
    t.setSubmittedAt(null);
    t.setReviewedAt(null);
    t.setReviewedByName(null);
    t.setReviewNote(null);
    return toResponses(List.of(t), clock.instant()).getFirst();
  }

  @Transactional
  public TestResponse duplicate(Long id) {
    TestEntity src = require(id);
    checkReadable(src);
    AuthenticatedUser me = CurrentUser.get();
    TestEntity copy = new TestEntity();
    copy.setTitle(Text.truncate(src.getTitle() + " (copy)", 255));
    copy.setType(src.getType());
    copy.setClassId(src.getClassId());
    copy.setSemester(src.getSemester());
    copy.setDurationMin(src.getDurationMin());
    copy.setStartAt(src.getStartAt());
    copy.setEndAt(src.getEndAt());
    copy.setInstructions(src.getInstructions());
    copy.setShuffleQuestions(src.isShuffleQuestions());
    copy.setShuffleOptions(src.isShuffleOptions());
    copy.setNegativeMarking(src.isNegativeMarking());
    copy.setShowResult(src.isShowResult());
    copy.setAllowSolutions(src.isAllowSolutions());
    copy.setFullscreen(src.isFullscreen());
    copy.setTabSwitchLimit(src.getTabSwitchLimit());
    copy.setCalculator(src.isCalculator());
    copy.setTargetSections(new ArrayList<>(src.getTargetSections()));
    copy.setCreatedByTeacherId(me.isTeacher() ? me.teacherId() : null);
    copy.setCreatedByUserId(me.userId());
    int position = 0;
    for (TestSectionEntity s : src.getSections()) {
      TestSectionEntity c = new TestSectionEntity();
      c.setTest(copy);
      c.setTitle(s.getTitle());
      c.setSubjectId(s.getSubjectId());
      c.setPosition(position++);
      c.setQuestionIds(new ArrayList<>(s.getQuestionIds()));
      copy.getSections().add(c);
    }
    tests.save(copy);
    return toResponses(List.of(copy), clock.instant()).getFirst();
  }

  /** Deletes the paper and (by cascade) every attempt at it. Questions stay in the bank. */
  @Transactional
  public void delete(Long id) {
    TestEntity t = require(id);
    checkWritable(t);
    tests.delete(t);
  }

  // ---- rules --------------------------------------------------------------------------------

  private void applyMetadata(TestEntity t, TestRequest req) {
    String title = Text.clean(req.getTitle());
    if (title == null) throw new BusinessRuleException("Test title is required.");
    AcademicLookup.ClassInfo cls = academic.requireClass(req.getClassId());

    Set<String> sections = new LinkedHashSet<>();
    for (String s : req.getSectionsFor() == null ? List.<String>of() : req.getSectionsFor()) {
      String c = Text.clean(s);
      if (c == null) continue;
      c = c.toUpperCase();
      if (!cls.sections().contains(c)) {
        throw new BusinessRuleException("Section " + c + " doesn't exist in " + cls.displayName() + ".");
      }
      sections.add(c);
    }
    if (sections.isEmpty()) throw new BusinessRuleException("Choose at least one section the test is for.");

    int semester = req.getSemester() == null ? 1 : req.getSemester();
    if (semester < 1 || semester > cls.semesters()) {
      throw new BusinessRuleException(cls.displayName() + " has " + cls.semesters() + " semester(s).");
    }
    Instant start = Times.toInstant(req.getStartAt());
    Instant end = Times.toInstant(req.getEndAt());
    if (start == null || end == null || !end.isAfter(start)) {
      throw new BusinessRuleException("The test must end after it starts.");
    }
    int duration = req.getDurationMin() == null ? 0 : req.getDurationMin();
    if (duration < 1) throw new BusinessRuleException("Duration must be at least a minute.");
    if (Duration.between(start, end).toMinutes() < duration) {
      throw new BusinessRuleException("The test window is shorter than the test's duration.");
    }

    t.setTitle(title);
    t.setType(TestEntity.Kind.valueOf(req.getType().name()));
    t.setClassId(cls.id());
    t.getTargetSections().clear();
    t.getTargetSections().addAll(sections);
    t.setSemester(semester);
    t.setDurationMin(duration);
    t.setStartAt(start);
    t.setEndAt(end);
    t.setInstructions(Text.clean(req.getInstructions()));

    TestSettings s = req.getSettings() == null ? new TestSettings() : req.getSettings();
    t.setShuffleQuestions(bool(s.getShuffleQuestions(), false));
    t.setShuffleOptions(bool(s.getShuffleOptions(), true));
    t.setNegativeMarking(bool(s.getNegativeMarking(), true));
    t.setShowResult(bool(s.getShowResult(), true));
    t.setAllowSolutions(bool(s.getAllowSolutions(), true));
    t.setFullscreen(bool(s.getFullscreen(), true));
    int limit = s.getTabSwitchLimit() == null ? 3 : s.getTabSwitchLimit();
    if (limit < 0) throw new BusinessRuleException("Tab-switch limit can't be negative.");
    t.setTabSwitchLimit(limit);
    t.setCalculator(bool(s.getCalculator(), false));
  }

  private void applySections(TestEntity t, List<TestSectionDto> incoming) {
    if (incoming == null || incoming.isEmpty()) throw new BusinessRuleException("A test needs at least one section.");
    AuthenticatedUser me = CurrentUser.get();
    Set<Long> mySubjects = me.isTeacher() ? academic.teacherSubjectIds(me.teacherId()) : null;

    Set<Long> allIds = incoming.stream()
        .flatMap(s -> s.getQuestionIds() == null ? java.util.stream.Stream.<Long>empty() : s.getQuestionIds().stream())
        .collect(Collectors.toSet());
    Map<Long, QuestionSnapshot> found = questions.byIds(allIds);

    Set<Long> seen = new HashSet<>();
    List<TestSectionEntity> built = new ArrayList<>();
    int position = 0;
    for (TestSectionDto dto : incoming) {
      AcademicLookup.SubjectInfo subject = academic.requireActiveSubject(dto.getSubjectId());
      if (!subject.classId().equals(t.getClassId())) {
        throw new BusinessRuleException(subject.name() + " is not a subject of this test's class.");
      }
      if (mySubjects != null && !mySubjects.contains(subject.id())) {
        throw new ForbiddenOperationException("You can only set sections for subjects assigned to you (" + subject.name() + ").");
      }
      List<Long> ids = dto.getQuestionIds() == null ? List.of() : dto.getQuestionIds();
      for (Long qid : ids) {
        QuestionSnapshot q = found.get(qid);
        if (q == null || q.deleted()) throw new BusinessRuleException("Question " + qid + " doesn't exist.");
        if (!q.subjectId().equals(subject.id())) {
          throw new BusinessRuleException("Question " + qid + " is not a " + subject.name() + " question.");
        }
        if (!seen.add(qid)) throw new BusinessRuleException("Question " + qid + " appears twice in the test.");
      }
      TestSectionEntity s = new TestSectionEntity();
      s.setTest(t);
      s.setTitle(Objects.requireNonNullElse(Text.clean(dto.getTitle()), subject.name()));
      s.setSubjectId(subject.id());
      s.setPosition(position++);
      s.setQuestionIds(new ArrayList<>(ids));
      built.add(s);
    }
    t.getSections().clear();
    t.getSections().addAll(built);
  }

  /** Frozen papers may still rename sections. */
  private void renameSections(TestEntity t, List<TestSectionDto> incoming) {
    for (int i = 0; i < t.getSections().size(); i++) {
      String title = Text.clean(incoming.get(i).getTitle());
      if (title != null) t.getSections().get(i).setTitle(title);
    }
  }

  private static boolean sameStructure(TestEntity t, List<TestSectionDto> incoming) {
    if (incoming == null || incoming.size() != t.getSections().size()) return false;
    for (int i = 0; i < incoming.size(); i++) {
      TestSectionEntity cur = t.getSections().get(i);
      TestSectionDto in = incoming.get(i);
      if (!cur.getSubjectId().equals(in.getSubjectId())) return false;
      if (!cur.getQuestionIds().equals(in.getQuestionIds() == null ? List.of() : in.getQuestionIds())) return false;
    }
    return true;
  }

  /**
   * "Publish" means two things. An admin's paper goes live at once. A teacher's is sent to the admin
   * and stays hidden from students until it is approved.
   */
  private void publishOrSubmit(TestEntity t) {
    requirePublishable(t);
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) {
      goLive(t);
      return;
    }
    if (t.isPublished()) return;
    if (!t.getEndAt().isAfter(clock.instant())) {
      throw new BusinessRuleException("The test window has already ended. Move it to a future time to publish.");
    }
    Set<Long> rejected = questions.rejectedAmong(allQuestionIds(t));
    if (!rejected.isEmpty()) {
      throw new BusinessRuleException(
          "This test has " + rejected.size() + " question(s) the admin sent back. Fix or remove them first.");
    }
    t.setReviewStatus(TestEntity.Review.PENDING);
    t.setSubmittedAt(clock.instant());
    t.setReviewedAt(null);
    t.setReviewedByName(null);
    t.setReviewNote(null);
  }

  private void requirePublishable(TestEntity t) {
    int count = t.getSections().stream().mapToInt(s -> s.getQuestionIds().size()).sum();
    if (count == 0) throw new BusinessRuleException("Add at least one question before publishing.");
    if (t.getSections().stream().anyMatch(s -> s.getQuestionIds().isEmpty())) {
      throw new BusinessRuleException("Every section needs at least one question before publishing.");
    }
  }

  private void goLive(TestEntity t) {
    Instant now = clock.instant();
    if (!t.isPublished()) {
      if (!t.getEndAt().isAfter(now)) {
        throw new BusinessRuleException("The test window has already ended. Move it to a future time to publish.");
      }
      t.setPublished(true);
      t.setPublishedAt(now);
    }
    String reviewer = CurrentUser.get().fullName();
    if (t.getReviewStatus() != TestEntity.Review.APPROVED) {
      t.setReviewStatus(TestEntity.Review.APPROVED);
      t.setReviewedAt(now);
      t.setReviewedByName(reviewer);
    }
    t.setReviewNote(null);
    questions.approvePending(allQuestionIds(t), reviewer, now);
  }

  private static Set<Long> allQuestionIds(TestEntity t) {
    return t.getSections().stream().flatMap(s -> s.getQuestionIds().stream()).collect(Collectors.toSet());
  }

  private void checkReadable(TestEntity t) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return;
    if (me.isTeacher()) {
      if (me.teacherId().equals(t.getCreatedByTeacherId())) return;
      Set<Long> mine = academic.teacherSubjectIds(me.teacherId());
      if (t.getSections().stream().anyMatch(s -> mine.contains(s.getSubjectId()))) return;
    }
    throw new NotFoundException("Test not found: " + t.getId());
  }

  private void checkWritable(TestEntity t) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return;
    if (me.isTeacher() && me.teacherId().equals(t.getCreatedByTeacherId())) return;
    throw new ForbiddenOperationException("Only the teacher who created this test (or an admin) can change it.");
  }

  private boolean hasAttempts(Long testId) {
    AttemptStatsPort p = attemptStats.getIfAvailable();
    return p != null && p.hasAttempts(testId);
  }

  private List<TestResponse> toResponses(List<TestEntity> list, Instant now) {
    if (list.isEmpty()) return List.of();
    Set<Long> classIds = list.stream().map(TestEntity::getClassId).collect(Collectors.toSet());
    Map<Long, AcademicLookup.ClassInfo> classes = academic.classes(classIds);
    Map<Long, QuestionSnapshot> qs = questions.byIds(
        list.stream().flatMap(t -> t.getSections().stream()).flatMap(s -> s.getQuestionIds().stream()).collect(Collectors.toSet()));
    Collection<Long> testIds = list.stream().map(TestEntity::getId).filter(Objects::nonNull).toList();
    AttemptStatsPort port = attemptStats.getIfAvailable();
    Map<Long, AttemptStatsPort.Counts> counts = port == null || testIds.isEmpty() ? Map.of() : port.countsFor(testIds);
    Map<Long, String> authors = academic.teacherNames(
        list.stream().map(TestEntity::getCreatedByTeacherId).filter(Objects::nonNull).collect(Collectors.toSet()));
    return list.stream()
        .map(t -> {
          double total = t.getSections().stream()
              .flatMap(s -> s.getQuestionIds().stream())
              .mapToDouble(id -> qs.containsKey(id) ? qs.get(id).marks() : 0)
              .sum();
          AttemptStatsPort.Counts c = counts.getOrDefault(t.getId(), new AttemptStatsPort.Counts(0, 0));
          AcademicLookup.ClassInfo cls = classes.get(t.getClassId());
          String author = t.getCreatedByTeacherId() == null ? "Admin" : authors.get(t.getCreatedByTeacherId());
          return TestMapper.toResponse(t, now, cls == null ? null : cls.displayName(), total, c.started(), c.submitted(), author);
        })
        .toList();
  }

  private TestEntity require(Long id) {
    return tests.findById(id).orElseThrow(() -> Exceptions.notFound("Test", id));
  }

  private static boolean bool(Boolean b, boolean dflt) {
    return b == null ? dflt : b;
  }
}
