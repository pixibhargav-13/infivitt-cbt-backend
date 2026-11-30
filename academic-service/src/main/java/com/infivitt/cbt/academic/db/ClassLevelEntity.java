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
@Table(name = "class_levels")
public class ClassLevelEntity extends BaseEntity {

  public enum Stream {
    SCIENCE,
    COMMERCE,
    ARTS
  }

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "board_id", nullable = false)
  private BoardEntity board;

  @Column(nullable = false, length = 100)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private Stream stream;

  @Column(nullable = false)
  private int semesters = 2;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "class_sections", joinColumns = @JoinColumn(name = "class_id"))
  @OrderColumn(name = "position")
  @Column(name = "section", nullable = false, length = 10)
  private List<String> sections = new ArrayList<>();

  /** "Class 11 Science · CBSE" - the label every screen uses. */
  public String displayName() {
    StringBuilder sb = new StringBuilder(name);
    if (stream != null) {
      String s = stream.name();
      sb.append(' ').append(s.charAt(0)).append(s.substring(1).toLowerCase());
    }
    if (board != null) sb.append(" · ").append(board.getCode());
    return sb.toString();
  }
}
