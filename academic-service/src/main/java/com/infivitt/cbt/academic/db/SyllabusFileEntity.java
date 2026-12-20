package com.infivitt.cbt.academic.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A syllabus PDF for a subject, or for one chapter of it. The bytes live in the row; lists read
 * {@link SyllabusFileRepository.Summary} so they never pull the document itself.
 */
@Getter
@Setter
@Entity
@Table(name = "syllabus_files")
public class SyllabusFileEntity extends BaseEntity {

  @Column(name = "subject_id", nullable = false)
  private Long subjectId;

  @Column(name = "chapter_id")
  private Long chapterId;

  @Column(nullable = false)
  private String title;

  @Column(name = "file_name", nullable = false)
  private String fileName;

  @Column(name = "size_bytes", nullable = false)
  private long sizeBytes;

  @Column(nullable = false, columnDefinition = "bytea")
  private byte[] data;

  @Column(name = "uploaded_by_user_id")
  private Long uploadedByUserId;

  @Column(name = "uploaded_by_name")
  private String uploadedByName;
}
