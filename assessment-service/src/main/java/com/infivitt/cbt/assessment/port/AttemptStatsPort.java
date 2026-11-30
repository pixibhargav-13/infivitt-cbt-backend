package com.infivitt.cbt.assessment.port;

import java.util.Collection;
import java.util.Map;

/**
 * Attempt figures the assessment module shows and guards on. Implemented by exam-service, which
 * depends on this module.
 */
public interface AttemptStatsPort {

  record Counts(long started, long submitted) {}

  Map<Long, Counts> countsFor(Collection<Long> testIds);

  boolean hasAttempts(Long testId);
}
