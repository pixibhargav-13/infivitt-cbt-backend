package com.infivitt.cbt.assessment.db;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestRepository extends JpaRepository<TestEntity, Long> {

  @Query("select distinct t from TestEntity t left join fetch t.sections where (:classId is null or t.classId = :classId) order by t.startAt desc, t.id desc")
  List<TestEntity> findAllWithSections(@Param("classId") Long classId);

  @Query("select distinct t from TestEntity t left join fetch t.sections where t.id in :ids")
  List<TestEntity> findWithSections(@Param("ids") Collection<Long> ids);

  /** Published tests for a class section - what a student may see. */
  @Query(
      """
      select distinct t from TestEntity t left join fetch t.sections
      where t.published = true and t.classId = :classId and :section member of t.targetSections
      order by t.startAt desc
      """)
  List<TestEntity> findPublishedFor(@Param("classId") Long classId, @Param("section") String section);

  @Query("select t.createdByTeacherId, count(t) from TestEntity t where t.createdByTeacherId is not null group by t.createdByTeacherId")
  List<Object[]> countPerTeacher();

  boolean existsByClassId(Long classId);

  @Query("select count(s) > 0 from TestSectionEntity s where s.subjectId = :subjectId")
  boolean subjectUsed(@Param("subjectId") Long subjectId);

  @Query("select t.id from TestEntity t where t.published = true and t.endAt < :now")
  List<Long> findClosedIds(@Param("now") Instant now);
}
