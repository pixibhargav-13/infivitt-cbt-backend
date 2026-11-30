package com.infivitt.cbt.assessment.service;

import com.infivitt.cbt.academic.port.TestUsagePort;
import com.infivitt.cbt.assessment.db.TestRepository;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TestUsageAdapter implements TestUsagePort {

  private final TestRepository tests;

  @Override
  public Map<Long, Long> testCountByTeacher() {
    Map<Long, Long> out = new HashMap<>();
    for (Object[] r : tests.countPerTeacher()) out.put((Long) r[0], ((Number) r[1]).longValue());
    return out;
  }

  @Override
  public boolean classHasTests(Long classId) {
    return tests.existsByClassId(classId);
  }

  @Override
  public boolean subjectHasTests(Long subjectId) {
    return tests.subjectUsed(subjectId);
  }
}
