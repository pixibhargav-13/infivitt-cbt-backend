package com.infivitt.cbt.academic.db;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<StudentEntity, Long> {

  @Query("select s from StudentEntity s where s.id = :id and s.deleted = false")
  Optional<StudentEntity> findActive(@Param("id") Long id);

  /** A removed student: their account still holds the email, so adding them again restores this row. */
  @Query("select s from StudentEntity s where s.deleted = true and lower(s.email) = lower(:email)")
  Optional<StudentEntity> findDeletedByEmail(@Param("email") String email);

  @Query("select s.id from StudentEntity s where s.userId = :userId")
  Optional<Long> findIdByUserId(@Param("userId") Long userId);

  @Query("select s from StudentEntity s where s.deleted = false and lower(s.email) = lower(:email)")
  Optional<StudentEntity> findActiveByEmail(@Param("email") String email);

  @Query(
      """
      select s from StudentEntity s
      where s.deleted = false
        and (:classId is null or s.classId = :classId)
        and (:section is null or s.section = :section)
        and (:status is null or s.status = :status)
        and (:q is null or lower(s.name) like :q or lower(s.rollNo) like :q or lower(s.email) like :q)
      """)
  Page<StudentEntity> search(
      @Param("classId") Long classId,
      @Param("section") String section,
      @Param("status") StudentEntity.Status status,
      @Param("q") String likePattern,
      Pageable pageable);

  /** Includes removed students - their past attempts still appear in reports. */
  @Query("select s from StudentEntity s where s.id in :ids")
  List<StudentEntity> findAnyByIds(@Param("ids") Collection<Long> ids);

  @Query("select s from StudentEntity s where s.deleted = false and s.id in :ids")
  List<StudentEntity> findActiveByIds(@Param("ids") Collection<Long> ids);

  @Query("select count(s) > 0 from StudentEntity s where s.deleted = false and s.classId = :classId and s.section = :section and lower(s.rollNo) = lower(:rollNo) and (:excludeId is null or s.id <> :excludeId)")
  boolean rollNoTaken(
      @Param("classId") Long classId,
      @Param("section") String section,
      @Param("rollNo") String rollNo,
      @Param("excludeId") Long excludeId);

  @Query("select s.userId from StudentEntity s where s.deleted = false and s.classId in :classIds")
  List<Long> findUserIdsByClassIds(@Param("classIds") Collection<Long> classIds);

  @Query("select count(s) from StudentEntity s where s.deleted = false and s.classId = :classId")
  long countActiveByClass(@Param("classId") Long classId);

  @Query("select count(s) from StudentEntity s where s.deleted = false and s.classId = :classId and s.section in :sections")
  long countInSections(@Param("classId") Long classId, @Param("sections") Collection<String> sections);

  @Query("select count(s) from StudentEntity s where s.deleted = false and s.status = 'ACTIVE' and s.classId = :classId and s.section in :sections")
  long countActiveInSections(@Param("classId") Long classId, @Param("sections") Collection<String> sections);

  @Query("select s.classId, count(s) from StudentEntity s where s.deleted = false group by s.classId")
  List<Object[]> countPerClass();

  @Query("select count(s) from StudentEntity s where s.deleted = false")
  long countAllActive();

  @Query("select count(s) from StudentEntity s where s.deleted = false and s.status = 'ACTIVE'")
  long countEnabled();
}
