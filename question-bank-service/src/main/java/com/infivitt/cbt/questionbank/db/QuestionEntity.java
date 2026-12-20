package com.infivitt.cbt.questionbank.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import com.infivitt.cbt.common.json.StringListConverter;
import com.infivitt.cbt.questionbank.domain.OptionItem;
import com.infivitt.cbt.questionbank.domain.PairItem;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "questions")
public class QuestionEntity extends BaseEntity {

  public enum Difficulty {
    EASY,
    MEDIUM,
    HARD
  }

  public enum Bloom {
    REMEMBER,
    UNDERSTAND,
    APPLY,
    ANALYSE,
    EVALUATE,
    CREATE
  }

  /** A teacher's question is PENDING until an admin approves or rejects it. */
  public enum Review {
    PENDING,
    APPROVED,
    REJECTED
  }

  @Column(name = "subject_id", nullable = false)
  private Long subjectId;

  @Column(name = "chapter_id", nullable = false)
  private Long chapterId;

  private String topic;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private QuestionKind type;

  @Column(nullable = false, columnDefinition = "text")
  private String text;

  @Column(columnDefinition = "text")
  private String reason;

  @Convert(converter = JsonConverters.OptionList.class)
  @Column(nullable = false, columnDefinition = "text")
  private List<OptionItem> options = new ArrayList<>();

  @Convert(converter = StringListConverter.class)
  @Column(nullable = false, columnDefinition = "text")
  private List<String> correct = new ArrayList<>();

  @Column(name = "answer_text", columnDefinition = "text")
  private String answerText;

  @Column(name = "numeric_value")
  private Double numericValue;

  @Column(name = "numeric_tolerance")
  private Double numericTolerance;

  @Convert(converter = JsonConverters.PairList.class)
  @Column(nullable = false, columnDefinition = "text")
  private List<PairItem> pairs = new ArrayList<>();

  @Column(columnDefinition = "text")
  private String explanation;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private Difficulty difficulty;

  @Column(nullable = false)
  private double marks;

  @Column(nullable = false)
  private double negative;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private Bloom bloom;

  @Convert(converter = StringListConverter.class)
  @Column(nullable = false, columnDefinition = "text")
  private List<String> tags = new ArrayList<>();

  @Column(name = "created_by_teacher_id")
  private Long createdByTeacherId;

  @Column(name = "created_by_user_id")
  private Long createdByUserId;

  @Enumerated(EnumType.STRING)
  @Column(name = "review_status", nullable = false, length = 10)
  private Review reviewStatus = Review.APPROVED;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "reviewed_by_name")
  private String reviewedByName;

  @Column(name = "review_note", columnDefinition = "text")
  private String reviewNote;

  @Column(nullable = false)
  private boolean deleted;

  @Version
  @Column(nullable = false)
  private long version;

  /** Everything that decides how an answer scores. A change to it triggers re-scoring. */
  public String scoringFingerprint() {
    return String.join("|",
        String.valueOf(type), String.valueOf(options), String.valueOf(correct), String.valueOf(answerText),
        String.valueOf(numericValue), String.valueOf(numericTolerance), String.valueOf(pairs),
        String.valueOf(marks), String.valueOf(negative));
  }
}
