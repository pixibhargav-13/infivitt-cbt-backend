package com.infivitt.cbt.exam.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import com.infivitt.cbt.common.json.Json;
import com.infivitt.cbt.exam.domain.Answer;
import com.infivitt.cbt.exam.domain.PaletteStatus;
import com.infivitt.cbt.exam.domain.Verdict;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** One question of one attempt: the answer, palette state, time spent and its score. */
@Getter
@Setter
@Entity
@Table(name = "attempt_answers")
public class AttemptAnswerEntity extends BaseEntity {

  @Column(name = "attempt_id", nullable = false)
  private Long attemptId;

  @Column(name = "question_id", nullable = false)
  private Long questionId;

  /** Canonical {@link Answer} as JSON; null when not answered. */
  @Column(columnDefinition = "text")
  private String answer;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private PaletteStatus status = PaletteStatus.NOT_VISITED;

  @Column(name = "time_spent_sec", nullable = false)
  private int timeSpentSec;

  @Enumerated(EnumType.STRING)
  @Column(length = 10)
  private Verdict verdict;

  @Column(nullable = false)
  private double awarded;

  @Column(name = "manual_marks")
  private Double manualMarks;

  @Column(name = "evaluator_remark", length = 2000)
  private String evaluatorRemark;

  @Column(name = "evaluated_by_user_id")
  private Long evaluatedByUserId;

  @Column(name = "evaluated_by_name")
  private String evaluatedByName;

  @Column(name = "evaluated_at")
  private Instant evaluatedAt;

  public Answer answerValue() {
    return Json.read(answer, Answer.class);
  }

  public void answerValue(Answer value) {
    this.answer = value == null ? null : Json.write(value);
  }
}
