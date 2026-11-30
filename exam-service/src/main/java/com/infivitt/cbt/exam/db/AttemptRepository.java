package com.infivitt.cbt.exam.db;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttemptRepository extends JpaRepository<AttemptEntity, Long> {

  Optional<AttemptEntity> findByTestIdAndStudentId(Long testId, Long studentId);

  /** Row lock: saves, proctoring events and submission of one attempt are serialized. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from AttemptEntity a where a.id = :id")
  Optional<AttemptEntity> lockById(@Param("id") Long id);

  List<AttemptEntity> findByStudentId(Long studentId);

  @Query("select a from AttemptEntity a where a.studentId = :studentId and a.submittedAt is not null order by a.submittedAt")
  List<AttemptEntity> findSubmittedByStudent(@Param("studentId") Long studentId);

  @Query("select a from AttemptEntity a where a.testId in :testIds")
  List<AttemptEntity> findByTestIds(@Param("testIds") Collection<Long> testIds);

  @Query("select a from AttemptEntity a where a.testId = :testId and a.submittedAt is not null")
  List<AttemptEntity> findSubmittedByTest(@Param("testId") Long testId);

  @Query("select a from AttemptEntity a where a.testId in :testIds and a.submittedAt is not null")
  List<AttemptEntity> findSubmittedByTests(@Param("testIds") Collection<Long> testIds);

  @Query("select a.testId, count(a), count(a.submittedAt) from AttemptEntity a where a.testId in :testIds group by a.testId")
  List<Object[]> countsPerTest(@Param("testIds") Collection<Long> testIds);

  boolean existsByTestId(Long testId);

  /**
   * Open attempts whose deadline has passed. SKIP LOCKED lets several app instances sweep at once
   * without handling the same attempt twice or waiting on a student's in-flight save.
   */
  @Query(
      value =
          """
          select id from attempts
          where submitted_at is null and deadline_at < :cutoff
          order by deadline_at
          limit :batch
          for update skip locked
          """,
      nativeQuery = true)
  List<Long> lockExpiredOpenIds(@Param("cutoff") Instant cutoff, @Param("batch") int batch);

  @Query(
      """
      select distinct a from AttemptEntity a
      where a.submittedAt is not null
        and a.id in (select aa.attemptId from AttemptAnswerEntity aa where aa.questionId = :questionId)
      """)
  List<AttemptEntity> findSubmittedContaining(@Param("questionId") Long questionId);
}
