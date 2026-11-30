package com.infivitt.cbt.academic.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "teachers")
public class TeacherEntity extends BaseEntity {

  public enum Status {
    ACTIVE,
    ON_LEAVE,
    INACTIVE
  }

  @Column(name = "user_id", nullable = false, unique = true)
  private Long userId;

  @Column(nullable = false)
  private String name;

  @Column(nullable = false)
  private String email;

  @Column(length = 32)
  private String phone;

  @Column(name = "emp_id", nullable = false, length = 64)
  private String empId;

  private String qualification;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Status status = Status.ACTIVE;

  @Column(name = "joined_at")
  private LocalDate joinedAt;

  @Column(name = "class_teacher_class_id")
  private Long classTeacherClassId;

  @Column(name = "class_teacher_section", length = 10)
  private String classTeacherSection;

  @Column(nullable = false)
  private boolean deleted;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "teacher_subjects", joinColumns = @JoinColumn(name = "teacher_id"))
  @Column(name = "subject_id", nullable = false)
  private Set<Long> subjectIds = new LinkedHashSet<>();
}
