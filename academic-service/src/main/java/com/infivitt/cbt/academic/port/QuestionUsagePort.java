package com.infivitt.cbt.academic.port;

import java.util.Collection;
import java.util.Map;

/**
 * What the question bank knows about academic records. Implemented by question-bank-service (which
 * depends on this module), so academic can show counts and refuse unsafe deletes without a
 * circular module dependency.
 */
public interface QuestionUsagePort {

  Map<Long, Long> questionCountBySubject();

  Map<Long, Long> questionCountByTeacher();

  long questionCountForChapters(Collection<Long> chapterIds);
}
