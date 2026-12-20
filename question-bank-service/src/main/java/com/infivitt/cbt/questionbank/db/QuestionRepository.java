package com.infivitt.cbt.questionbank.db;

import com.infivitt.cbt.questionbank.domain.QuestionKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<QuestionEntity, Long> {

  @Query("select q from QuestionEntity q where q.id = :id and q.deleted = false")
  Optional<QuestionEntity> findActive(@Param("id") Long id);

  /**
   * Bank search. {@code scoped=false} means no subject restriction (admin); otherwise only questions
   * in {@code scope} (a teacher's subjects).
   */
  @Query(
      """
      select q from QuestionEntity q
      where q.deleted = false
        and (:scoped = false or q.subjectId in :scope)
        and (:subjectId is null or q.subjectId = :subjectId)
        and (:chapterId is null or q.chapterId = :chapterId)
        and (:type is null or q.type = :type)
        and (:difficulty is null or q.difficulty = :difficulty)
        and (:createdBy is null or q.createdByTeacherId = :createdBy)
        and (:review is null or q.reviewStatus = :review)
        and (:q is null or lower(q.text) like :q or lower(q.topic) like :q or lower(cast(q.tags as string)) like :q)
      """)
  Page<QuestionEntity> search(
      @Param("scoped") boolean scoped,
      @Param("scope") Collection<Long> scope,
      @Param("subjectId") Long subjectId,
      @Param("chapterId") Long chapterId,
      @Param("type") QuestionKind type,
      @Param("difficulty") QuestionEntity.Difficulty difficulty,
      @Param("createdBy") Long createdBy,
      @Param("review") QuestionEntity.Review review,
      @Param("q") String likePattern,
      Pageable pageable);

  /** Includes deleted questions - tests and results that used them still need them. */
  @Query("select q from QuestionEntity q where q.id in :ids")
  List<QuestionEntity> findAnyByIds(@Param("ids") Collection<Long> ids);

  @Query("select q from QuestionEntity q where q.deleted = false and q.id in :ids")
  List<QuestionEntity> findActiveByIds(@Param("ids") Collection<Long> ids);

  @Query("select q.id from QuestionEntity q where q.deleted = false and q.reviewStatus = :review and q.id in :ids")
  List<Long> findIdsByReview(@Param("ids") Collection<Long> ids, @Param("review") QuestionEntity.Review review);

  @Query("select count(q) from QuestionEntity q where q.deleted = false and q.reviewStatus = :review")
  long countByReview(@Param("review") QuestionEntity.Review review);

  @Query("select q.subjectId, count(q) from QuestionEntity q where q.deleted = false group by q.subjectId")
  List<Object[]> countPerSubject();

  @Query("select q.createdByTeacherId, count(q) from QuestionEntity q where q.deleted = false and q.createdByTeacherId is not null group by q.createdByTeacherId")
  List<Object[]> countPerTeacher();

  @Query("select count(q) from QuestionEntity q where q.deleted = false and q.chapterId in :chapterIds")
  long countInChapters(@Param("chapterIds") Collection<Long> chapterIds);

  @Query("select count(q) from QuestionEntity q where q.deleted = false")
  long countActive();

  @Query("select count(q) from QuestionEntity q where q.deleted = false and q.subjectId in :subjectIds")
  long countInSubjects(@Param("subjectIds") Collection<Long> subjectIds);

  @Query("select count(q) from QuestionEntity q where q.deleted = false and q.createdByTeacherId = :teacherId")
  long countByTeacher(@Param("teacherId") Long teacherId);
}
