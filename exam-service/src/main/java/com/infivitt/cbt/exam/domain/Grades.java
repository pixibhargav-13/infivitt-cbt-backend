package com.infivitt.cbt.exam.domain;

/** CBSE nine-point grade scale - identical to the frontend's grade(). Pass mark is 33%. */
public final class Grades {

  public static final double PASS_PERCENT = 33;

  public record Grade(String grade, String color) {}

  private Grades() {}

  public static Grade of(double percent) {
    if (percent >= 91) return new Grade("A1", "#0B8A5E");
    if (percent >= 81) return new Grade("A2", "#0B8A5E");
    if (percent >= 71) return new Grade("B1", "#0047BA");
    if (percent >= 61) return new Grade("B2", "#0047BA");
    if (percent >= 51) return new Grade("C1", "#B45309");
    if (percent >= 41) return new Grade("C2", "#B45309");
    if (percent >= 33) return new Grade("D", "#C2410C");
    return new Grade("E", "#DC2626");
  }
}
