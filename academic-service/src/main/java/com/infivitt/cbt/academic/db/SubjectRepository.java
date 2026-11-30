package com.infivitt.cbt.academic.db;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubjectRepository extends JpaRepository<SubjectEntity, Long> {

  @Query("select s from SubjectEntity s where s.id = :id and s.deleted = false")
  Optional<SubjectEntity> findActive(@Param("id") Long id);

  @Query(
      """
      select s from SubjectEntity s
      where s.deleted = false and (:classId is null or s.classLevel.id = :classId)
      order by s.classLevel.id, s.name
      """)
  List<SubjectEntity> findActiveByClass(@Param("classId") Long classId);

  @Query("select s from SubjectEntity s where s.deleted = false and s.id in :ids order by s.name")
  List<SubjectEntity> findActiveByIds(@Param("ids") Collection<Long> ids);

  /** Includes deleted subjects - for labelling old tests and results. */
  @Query("select s from SubjectEntity s where s.id in :ids")
  List<SubjectEntity> findAnyByIds(@Param("ids") Collection<Long> ids);

  @Query("select count(s) from SubjectEntity s where s.deleted = false and s.classLevel.id = :classId")
  long countActiveByClass(@Param("classId") Long classId);

  @Query("select count(s) > 0 from SubjectEntity s where s.deleted = false and s.classLevel.id = :classId and lower(s.code) = lower(:code) and (:excludeId is null or s.id <> :excludeId)")
  boolean codeTaken(@Param("classId") Long classId, @Param("code") String code, @Param("excludeId") Long excludeId);

  @Query("select count(s) from SubjectEntity s where s.deleted = false")
  long countActive();
}
