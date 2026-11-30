package com.infivitt.cbt.exam.domain;

/** The question palette state the student sees (and the API's QStatus). */
public enum PaletteStatus {
  NOT_VISITED("notVisited"),
  NOT_ANSWERED("notAnswered"),
  ANSWERED("answered"),
  MARKED("marked"),
  ANSWERED_MARKED("answeredMarked");

  private final String wire;

  PaletteStatus(String wire) {
    this.wire = wire;
  }

  public String wire() {
    return wire;
  }

  public static PaletteStatus fromWire(String value) {
    for (PaletteStatus s : values()) if (s.wire.equals(value)) return s;
    throw new IllegalArgumentException("Unknown status " + value);
  }
}
