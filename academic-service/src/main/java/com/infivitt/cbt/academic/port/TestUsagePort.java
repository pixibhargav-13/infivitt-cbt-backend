package com.infivitt.cbt.academic.port;

import java.util.Map;

/** What the assessment module knows about academic records. Implemented by assessment-service. */
public interface TestUsagePort {

  Map<Long, Long> testCountByTeacher();

  boolean classHasTests(Long classId);

  boolean subjectHasTests(Long subjectId);
}
