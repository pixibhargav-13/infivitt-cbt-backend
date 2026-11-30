package com.infivitt.cbt.academic.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "students")
public class StudentEntity extends BaseEntity {

  public enum Status {
    ACTIVE,
    INACTIVE
  }

  @Column(name = "user_id", nullable = false, unique = true)
  private Long userId;

  @Column(nullable = false)
  private String name;

  @Column(name = "roll_no", nullable = false, length = 32)
  private String rollNo;

  @Column(name = "class_id", nullable = false)
  private Long classId;

  @Column(nullable = false, length = 10)
  private String section;

  @Column(nullable = false)
  private String email;

  @Column(length = 32)
  private String phone;

  private String guardian;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Status status = Status.ACTIVE;

  @Column(nullable = false)
  private boolean deleted;
}
