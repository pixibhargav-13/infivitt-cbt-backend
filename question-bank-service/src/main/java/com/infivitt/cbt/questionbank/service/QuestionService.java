package com.infivitt.cbt.questionbank.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.api.questionbank.model.Difficulty;
import com.infivitt.cbt.api.questionbank.model.QuestionImportError;
import com.infivitt.cbt.api.questionbank.model.QuestionImportResponse;
import com.infivitt.cbt.api.questionbank.model.QuestionPage;
import com.infivitt.cbt.api.questionbank.model.QuestionRequest;
import com.infivitt.cbt.api.questionbank.model.QuestionResponse;
import com.infivitt.cbt.api.questionbank.model.QuestionReviewStatus;
import com.infivitt.cbt.api.questionbank.model.QuestionType;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.common.util.Pages;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.questionbank.db.QuestionEntity;
import com.infivitt.cbt.questionbank.db.QuestionRepository;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import com.infivitt.cbt.questionbank.domain.QuestionScoringChangedEvent;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QuestionService {

  private static final String ADMIN_AUTHOR = "Admin";

  private final QuestionRepository questions;
  private final AcademicLookup academic;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional(readOnly = true)
  public QuestionPage list(
      Long subjectId, Long chapterId, QuestionType type, Difficulty difficulty, Long createdBy,
      QuestionReviewStatus review, String q, Integer page, Integer size) {
    AuthenticatedUser me = CurrentUser.get();
    boolean scoped = !me.isAdmin();
    Collection<Long> scope = scoped ? nonEmpty(academic.teacherSubjectIds(me.teacherId())) : List.of(-1L);
    Page<QuestionEntity> result =
        questions.search(
            scoped,
            scope,
            subjectId,
            chapterId,
            type == null ? null : QuestionKind.valueOf(type.name()),
            difficulty == null ? null : QuestionEntity.Difficulty.valueOf(difficulty.name()),
            createdBy,
            review == null ? null : QuestionEntity.Review.valueOf(review.name()),
            Text.likePattern(q),
            Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
    Map<Long, String> authors = authors(result.getContent());
    return new QuestionPage()
        .items(result.getContent().stream().map(e -> QuestionMapper.toResponse(e, author(e, authors))).toList())
        .page(result.getNumber())
        .size(result.getSize())
        .totalItems(result.getTotalElements())
        .totalPages(result.getTotalPages());
  }

  @Transactional(readOnly = true)
  public QuestionResponse get(Long id) {
    QuestionEntity q = require(id);
    checkReadable(q.getSubjectId());
    return toResponse(q);
  }

  @Transactional
  public QuestionResponse create(QuestionRequest req) {
    QuestionEntity q = build(req);
    return toResponse(questions.save(q));
  }

  @Transactional
  public QuestionResponse update(Long id, QuestionRequest req) {
    QuestionEntity q = require(id);
    checkWritable(q.getSubjectId());
    String before = q.scoringFingerprint();
    applyChecked(q, req);
    markForReview(q);
    if (!before.equals(q.scoringFingerprint())) {
      events.publishEvent(new QuestionScoringChangedEvent(q.getId()));
    }
    return toResponse(q);
  }

  @Transactional
  public QuestionResponse duplicate(Long id) {
    QuestionEntity source = require(id);
    checkReadable(source.getSubjectId());
    return toResponse(questions.save(build(QuestionMapper.toRequest(source))));
  }

  /** Admin: approve questions that are waiting. Ids that are not waiting are left as they are. */
  @Transactional
  public void approve(List<Long> ids) {
    if (ids == null || ids.isEmpty()) return;
    AuthenticatedUser me = CurrentUser.get();
    for (QuestionEntity q : questions.findActiveByIds(ids)) {
      if (q.getReviewStatus() == QuestionEntity.Review.APPROVED) continue;
      q.setReviewStatus(QuestionEntity.Review.APPROVED);
      q.setReviewedAt(clock.instant());
      q.setReviewedByName(me.fullName());
      q.setReviewNote(null);
    }
  }

  /** Admin: send a question back to its author. */
  @Transactional
  public QuestionResponse reject(Long id, String note) {
    String reason = Text.clean(note);
    if (reason == null) throw new BusinessRuleException("Say what should be fixed.");
    QuestionEntity q = require(id);
    q.setReviewStatus(QuestionEntity.Review.REJECTED);
    q.setReviewedAt(clock.instant());
    q.setReviewedByName(CurrentUser.get().fullName());
    q.setReviewNote(reason);
    return toResponse(q);
  }

  /** Soft delete: tests and results that already use the question keep it. */
  @Transactional
  public void delete(Long id) {
    QuestionEntity q = require(id);
    checkWritable(q.getSubjectId());
    q.setDeleted(true);
  }

  @Transactional
  public void deleteMany(List<Long> ids) {
    if (ids == null || ids.isEmpty()) return;
    List<QuestionEntity> found = questions.findActiveByIds(ids);
    for (QuestionEntity q : found) checkWritable(q.getSubjectId());
    found.forEach(q -> q.setDeleted(true));
  }

  /**
   * Validates every row first; rows that fail are reported with their position and skipped, the
   * rest are saved together.
   */
  @Transactional
  public QuestionImportResponse importAll(List<QuestionRequest> rows) {
    List<QuestionEntity> valid = new ArrayList<>();
    List<QuestionImportError> errors = new ArrayList<>();
    for (int i = 0; i < rows.size(); i++) {
      try {
        valid.add(build(rows.get(i)));
      } catch (BusinessRuleException | NotFoundException | ForbiddenOperationException e) {
        errors.add(new QuestionImportError().row(i + 1).message(e.getMessage()));
      }
    }
    List<QuestionEntity> saved = questions.saveAll(valid);
    return new QuestionImportResponse()
        .created(saved.size())
        .ids(saved.stream().map(QuestionEntity::getId).toList())
        .errors(errors);
  }

  // ---- internals ----------------------------------------------------------------------------

  private QuestionEntity build(QuestionRequest req) {
    AuthenticatedUser me = CurrentUser.get();
    QuestionEntity q = new QuestionEntity();
    applyChecked(q, req);
    q.setCreatedByTeacherId(me.isTeacher() ? me.teacherId() : null);
    q.setCreatedByUserId(me.userId());
    markForReview(q);
    return q;
  }

  private void applyChecked(QuestionEntity q, QuestionRequest req) {
    if (req.getSubjectId() == null || req.getChapterId() == null || req.getType() == null || req.getDifficulty() == null) {
      throw new BusinessRuleException("Subject, chapter, type and difficulty are required.");
    }
    academic.requireActiveSubject(req.getSubjectId());
    checkWritable(req.getSubjectId());
    if (!academic.chapterBelongsTo(req.getChapterId(), req.getSubjectId())) {
      throw new BusinessRuleException("The chapter doesn't belong to the chosen subject.");
    }
    QuestionValidator.apply(q, req);
    q.setSubjectId(req.getSubjectId());
    q.setChapterId(req.getChapterId());
  }

  /**
   * What a teacher writes or changes waits for an admin; what an admin writes is approved as written.
   * An admin's edit leaves the state alone, so tidying a waiting question doesn't approve it by accident.
   */
  private void markForReview(QuestionEntity q) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) {
      if (q.getId() != null) return;
      q.setReviewStatus(QuestionEntity.Review.APPROVED);
      q.setReviewedAt(clock.instant());
      q.setReviewedByName(me.fullName());
    } else {
      q.setReviewStatus(QuestionEntity.Review.PENDING);
      q.setReviewedAt(null);
      q.setReviewedByName(null);
    }
    q.setReviewNote(null);
  }

  private void checkReadable(Long subjectId) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return;
    if (me.isTeacher() && academic.teacherSubjectIds(me.teacherId()).contains(subjectId)) return;
    throw new NotFoundException("Question not found");
  }

  private void checkWritable(Long subjectId) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return;
    if (me.isTeacher() && academic.teacherSubjectIds(me.teacherId()).contains(subjectId)) return;
    throw new ForbiddenOperationException("You can only manage questions in the subjects assigned to you.");
  }

  private QuestionEntity require(Long id) {
    return questions.findActive(id).orElseThrow(() -> Exceptions.notFound("Question", id));
  }

  private QuestionResponse toResponse(QuestionEntity q) {
    return QuestionMapper.toResponse(q, author(q, authors(List.of(q))));
  }

  private Map<Long, String> authors(Collection<QuestionEntity> list) {
    Set<Long> ids = list.stream().map(QuestionEntity::getCreatedByTeacherId).filter(Objects::nonNull).collect(Collectors.toSet());
    return academic.teacherNames(ids);
  }

  private static String author(QuestionEntity q, Map<Long, String> names) {
    return q.getCreatedByTeacherId() == null ? ADMIN_AUTHOR : names.get(q.getCreatedByTeacherId());
  }

  private static Collection<Long> nonEmpty(Set<Long> ids) {
    // "in ()" is not valid SQL; an id that can't exist keeps the query well-formed and empty.
    return ids.isEmpty() ? List.of(-1L) : new HashSet<>(ids);
  }
}
