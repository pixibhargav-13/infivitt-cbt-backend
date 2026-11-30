package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.academic.service.AcademicLookup;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Who may see results and mark answers for a test. */
@Component
@RequiredArgsConstructor
public class ExamAccess {

  private final AcademicLookup academic;

  /** Staff view of a test's results: admins, its author, and teachers of any of its subjects. */
  public boolean staffCanView(TestSnapshot test) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return true;
    if (!me.isTeacher()) return false;
    if (me.teacherId().equals(test.createdByTeacherId())) return true;
    Set<Long> mine = academic.teacherSubjectIds(me.teacherId());
    return test.subjectIds().stream().anyMatch(mine::contains);
  }

  public void requireStaffView(TestSnapshot test) {
    if (!staffCanView(test)) throw new NotFoundException("Test not found: " + test.id());
  }

  /** Subjects whose answers the caller may mark; null means all (admin). */
  public Set<Long> markableSubjects() {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return null;
    if (me.isTeacher()) return academic.teacherSubjectIds(me.teacherId());
    return Set.of();
  }
}
