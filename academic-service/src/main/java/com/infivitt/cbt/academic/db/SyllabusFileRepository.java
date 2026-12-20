package com.infivitt.cbt.academic.db;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SyllabusFileRepository extends JpaRepository<SyllabusFileEntity, Long> {

  /** Everything about a document except its bytes. */
  record Summary(
      Long id, Long subjectId, Long chapterId, String title, String fileName, long sizeBytes,
      Long uploadedByUserId, String uploadedByName, Instant createdAt) {}

  String SUMMARY =
      "select new com.infivitt.cbt.academic.db.SyllabusFileRepository$Summary("
          + "f.id, f.subjectId, f.chapterId, f.title, f.fileName, f.sizeBytes, f.uploadedByUserId, f.uploadedByName, f.createdAt) "
          + "from SyllabusFileEntity f ";

  @Query(SUMMARY + "where f.subjectId = :subjectId order by f.createdAt desc, f.id desc")
  List<Summary> summariesBySubject(@Param("subjectId") Long subjectId);

  @Query(SUMMARY + "where f.id = :id")
  Optional<Summary> summary(@Param("id") Long id);

  @Query("select count(f) from SyllabusFileEntity f where f.subjectId = :subjectId")
  long countBySubject(@Param("subjectId") Long subjectId);
}
