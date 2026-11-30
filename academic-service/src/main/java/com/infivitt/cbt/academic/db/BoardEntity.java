package com.infivitt.cbt.academic.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "boards")
public class BoardEntity extends BaseEntity {

  @Column(nullable = false)
  private String name;

  @Column(nullable = false, length = 32)
  private String code;

  @Column(length = 1000)
  private String description;

  private String medium;

  @Column(length = 7)
  private String color;
}
