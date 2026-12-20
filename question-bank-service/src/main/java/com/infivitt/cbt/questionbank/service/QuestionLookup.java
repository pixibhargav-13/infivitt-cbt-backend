package com.infivitt.cbt.questionbank.service;

import com.infivitt.cbt.questionbank.db.QuestionRepository;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import com.infivitt.cbt.questionbank.db.QuestionEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read access to questions for the assessment, exam and report modules. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionLookup {

  private final QuestionRepository questions;

  /** Snapshots by id, including deleted questions (existing tests and results still use them). */
  public Map<Long, QuestionSnapshot> byIds(Collection<Long> ids) {
    Map<Long, QuestionSnapshot> out = new LinkedHashMap<>();
    if (ids == null || ids.isEmpty()) return out;
    questions.findAnyByIds(ids).forEach(q -> out.put(q.getId(), QuestionMapper.toSnapshot(q)));
    return out;
  }

  /** Ids among {@code ids} that an admin has rejected - a paper may not be sent for approval with these. */
  public Set<Long> rejectedAmong(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return Set.of();
    return new HashSet<>(questions.findIdsByReview(ids, QuestionEntity.Review.REJECTED));
  }

  /** Approving a paper approves the questions in it: the admin has just read them. */
  @Transactional
  public void approvePending(Collection<Long> ids, String reviewerName, Instant now) {
    if (ids == null || ids.isEmpty()) return;
    for (QuestionEntity q : questions.findActiveByIds(ids)) {
      if (q.getReviewStatus() != QuestionEntity.Review.PENDING) continue;
      q.setReviewStatus(QuestionEntity.Review.APPROVED);
      q.setReviewedAt(now);
      q.setReviewedByName(reviewerName);
      q.setReviewNote(null);
    }
  }

  public long pendingReviewCount() {
    return questions.countByReview(QuestionEntity.Review.PENDING);
  }

  public long activeCount() {
    return questions.countActive();
  }

  public long countInSubjects(Collection<Long> subjectIds) {
    return subjectIds == null || subjectIds.isEmpty() ? 0 : questions.countInSubjects(subjectIds);
  }

  public long countByTeacher(Long teacherId) {
    return questions.countByTeacher(teacherId);
  }

  public Map<Long, Long> countPerSubject() {
    Map<Long, Long> out = new LinkedHashMap<>();
    for (Object[] r : questions.countPerSubject()) out.put((Long) r[0], ((Number) r[1]).longValue());
    return out;
  }
}
