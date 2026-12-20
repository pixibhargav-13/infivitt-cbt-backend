package com.infivitt.cbt.assessment.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tests")
public class TestEntity extends BaseEntity {

  public enum Kind {
    CLASS_TEST,
    UNIT_TEST,
    MID_SEMESTER,
    END_SEMESTER,
    PRACTICE,
    MOCK_TEST
  }

  /** NONE until the teacher publishes; PENDING while it waits for an admin; then APPROVED or REJECTED. */
  public enum Review {
    NONE,
    PENDING,
    APPROVED,
    REJECTED
  }

  @Column(nullable = false)
  private String title;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Kind type;

  @Column(name = "class_id", nullable = false)
  private Long classId;

  @Column(nullable = false)
  private int semester = 1;

  @Column(name = "duration_min", nullable = false)
  private int durationMin;

  @Column(name = "start_at", nullable = false)
  private Instant startAt;

  @Column(name = "end_at", nullable = false)
  private Instant endAt;

  @Column(columnDefinition = "text")
  private String instructions;

  @Column(name = "shuffle_questions", nullable = false)
  private boolean shuffleQuestions;

  @Column(name = "shuffle_options", nullable = false)
  private boolean shuffleOptions = true;

  @Column(name = "negative_marking", nullable = false)
  private boolean negativeMarking = true;

  @Column(name = "show_result", nullable = false)
  private boolean showResult = true;

  @Column(name = "allow_solutions", nullable = false)
  private boolean allowSolutions = true;

  @Column(nullable = false)
  private boolean fullscreen = true;

  @Column(name = "tab_switch_limit", nullable = false)
  private int tabSwitchLimit = 3;

  @Column(nullable = false)
  private boolean calculator;

  @Column(nullable = false)
  private boolean published;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "review_status", nullable = false, length = 10)
  private Review reviewStatus = Review.NONE;

  @Column(name = "submitted_at")
  private Instant submittedAt;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "reviewed_by_name")
  private String reviewedByName;

  @Column(name = "review_note", columnDefinition = "text")
  private String reviewNote;

  @Column(name = "created_by_teacher_id")
  private Long createdByTeacherId;

  @Column(name = "created_by_user_id")
  private Long createdByUserId;

  @Version
  @Column(nullable = false)
  private long version;

  /** Class sections the test is for ("A", "B"). */
  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "test_target_sections", joinColumns = @JoinColumn(name = "test_id"))
  @OrderColumn(name = "position")
  @Column(name = "section", nullable = false, length = 10)
  private List<String> targetSections = new ArrayList<>();

  @OneToMany(mappedBy = "test", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("position ASC")
  private List<TestSectionEntity> sections = new ArrayList<>();
}
