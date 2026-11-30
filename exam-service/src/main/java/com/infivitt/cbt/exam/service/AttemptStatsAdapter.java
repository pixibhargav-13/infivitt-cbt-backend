package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.assessment.port.AttemptStatsPort;
import com.infivitt.cbt.exam.db.AttemptRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttemptStatsAdapter implements AttemptStatsPort {

  private final AttemptRepository attempts;

  @Override
  public Map<Long, Counts> countsFor(Collection<Long> testIds) {
    Map<Long, Counts> out = new HashMap<>();
    if (testIds.isEmpty()) return out;
    for (Object[] r : attempts.countsPerTest(testIds)) {
      out.put((Long) r[0], new Counts(((Number) r[1]).longValue(), ((Number) r[2]).longValue()));
    }
    return out;
  }

  @Override
  public boolean hasAttempts(Long testId) {
    return attempts.existsByTestId(testId);
  }
}
