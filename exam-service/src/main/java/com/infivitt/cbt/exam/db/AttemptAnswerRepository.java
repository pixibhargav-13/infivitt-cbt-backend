package com.infivitt.cbt.exam.db;

import com.infivitt.cbt.exam.domain.Verdict;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswerEntity, Long> {

  List<AttemptAnswerEntity> findByAttemptId(Long attemptId);

  Optional<AttemptAnswerEntity> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);

  @Query("select aa from AttemptAnswerEntity aa where aa.attemptId in :attemptIds")
  List<AttemptAnswerEntity> findByAttemptIds(@Param("attemptIds") Collection<Long> attemptIds);

  /** Manual-marking work: answers waiting for marks, optionally with those already marked. */
  @Query(
      """
      select aa from AttemptAnswerEntity aa
      where (aa.verdict = :pending or (:includeEvaluated = true and aa.manualMarks is not null))
        and (:testId is null or aa.attemptId in (select a.id from AttemptEntity a where a.testId = :testId))
      order by aa.attemptId, aa.questionId
      """)
  List<AttemptAnswerEntity> findEvaluationWork(
      @Param("pending") Verdict pending,
      @Param("includeEvaluated") boolean includeEvaluated,
      @Param("testId") Long testId);

  @Query("select aa.questionId from AttemptAnswerEntity aa where aa.verdict = :pending")
  List<Long> findPendingQuestionIds(@Param("pending") Verdict pending);
}
