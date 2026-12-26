package com.infivitt.cbt.academic.db;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherRepository extends JpaRepository<TeacherEntity, Long> {

  @Query("select t from TeacherEntity t where t.id = :id and t.deleted = false")
  Optional<TeacherEntity> findActive(@Param("id") Long id);

  /** A removed teacher: their account still holds the email, so adding them again restores this row. */
  @Query("select t from TeacherEntity t where t.deleted = true and lower(t.email) = lower(:email)")
  Optional<TeacherEntity> findDeletedByEmail(@Param("email") String email);

  @Query("select t.id from TeacherEntity t where t.userId = :userId")
  Optional<Long> findIdByUserId(@Param("userId") Long userId);

  @Query(
      """
      select distinct t from TeacherEntity t left join t.subjectIds sid
      where t.deleted = false
        and (:status is null or t.status = :status)
        and (:subjectId is null or sid = :subjectId)
        and (:q is null or lower(t.name) like :q or lower(t.email) like :q or lower(t.empId) like :q)
      order by t.name
      """)
  List<TeacherEntity> search(
      @Param("q") String likePattern,
      @Param("status") TeacherEntity.Status status,
      @Param("subjectId") Long subjectId);

  @Query("select distinct t from TeacherEntity t join t.subjectIds sid where t.deleted = false and sid = :subjectId")
  List<TeacherEntity> findBySubject(@Param("subjectId") Long subjectId);

  @Query("select t from TeacherEntity t where t.id in :ids")
  List<TeacherEntity> findAnyByIds(@Param("ids") Collection<Long> ids);

  @Query("select count(t) > 0 from TeacherEntity t where t.deleted = false and lower(t.empId) = lower(:empId) and (:excludeId is null or t.id <> :excludeId)")
  boolean empIdTaken(@Param("empId") String empId, @Param("excludeId") Long excludeId);

  @Query("select count(t) from TeacherEntity t where t.deleted = false")
  long countActive();

  @Query("select coalesce(max(t.id), 0) from TeacherEntity t")
  long maxId();

  @Query("select count(t) > 0 from TeacherEntity t where t.deleted = false and t.classTeacherClassId = :classId")
  boolean isClassTeacherOfClass(@Param("classId") Long classId);
}
