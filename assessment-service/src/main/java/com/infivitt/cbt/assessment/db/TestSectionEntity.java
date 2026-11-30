package com.infivitt.cbt.assessment.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "test_sections")
public class TestSectionEntity extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "test_id", nullable = false)
  private TestEntity test;

  @Column(nullable = false)
  private String title;

  @Column(name = "subject_id", nullable = false)
  private Long subjectId;

  @Column(nullable = false)
  private int position;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "test_section_questions", joinColumns = @JoinColumn(name = "section_id"))
  @OrderColumn(name = "position")
  @Column(name = "question_id", nullable = false)
  private List<Long> questionIds = new ArrayList<>();
}
