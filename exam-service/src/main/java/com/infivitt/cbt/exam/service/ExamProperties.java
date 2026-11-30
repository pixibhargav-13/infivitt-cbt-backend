package com.infivitt.cbt.exam.service;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.exam")
public class ExamProperties {

  /**
   * Seconds after the deadline during which a save or submit is still accepted - covers the
   * round-trip of the final autosave from a slow connection. Beyond it the attempt is closed.
   */
  private int graceSeconds = 30;

  /**
   * Show solutions only after the test window closes, even when the test allows solutions. Stops a
   * student who finishes early from passing the answer key to classmates still writing.
   */
  private boolean solutionsAfterWindowCloses = true;

  /** How often the sweeper submits attempts whose time ran out (students who closed the tab). */
  private long sweepIntervalMs = 30_000;

  /** Attempts closed per sweep batch. */
  private int sweepBatchSize = 200;
}
