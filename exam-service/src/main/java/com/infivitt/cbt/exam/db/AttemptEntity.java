package com.infivitt.cbt.exam.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "attempts")
public class AttemptEntity extends BaseEntity {

  @Column(name = "test_id", nullable = false)
  private Long testId;

  @Column(name = "student_id", nullable = false)
  private Long studentId;

  @Column(name = "started_at", nullable = false)
  private Instant startedAt;

  /** min(start + duration, test end) - fixed when the attempt starts. */
  @Column(name = "deadline_at", nullable = false)
  private Instant deadlineAt;

  @Column(name = "submitted_at")
  private Instant submittedAt;

  @Column(name = "submit_reason")
  private String submitReason;

  @Column(name = "tab_switches", nullable = false)
  private int tabSwitches;

  @Column(name = "fullscreen_exits", nullable = false)
  private int fullscreenExits;

  // ---- cached score (refreshed by ScoringService) ----

  @Column(nullable = false)
  private double score;

  @Column(nullable = false)
  private double total;

  @Column(nullable = false)
  private double percent;

  @Column(name = "correct_count", nullable = false)
  private int correctCount;

  @Column(name = "wrong_count", nullable = false)
  private int wrongCount;

  @Column(name = "partial_count", nullable = false)
  private int partialCount;

  @Column(name = "skipped_count", nullable = false)
  private int skippedCount;

  @Column(name = "pending_count", nullable = false)
  private int pendingCount;

  @Column(length = 64)
  private String ip;

  @Column(name = "user_agent", length = 500)
  private String userAgent;

  @Version
  @Column(nullable = false)
  private long version;

  public boolean isSubmitted() {
    return submittedAt != null;
  }
}
