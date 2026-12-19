package com.infivitt.cbt.usermanagement.service;

import java.util.Set;

/**
 * Which student accounts a teacher may issue a temporary password for. Implemented by the academic
 * module (which knows classes and subjects); the interface lives here for the same reason as
 * {@link ProfileLinkResolver}.
 */
public interface PasswordResetScope {

  /** Account ids of the students in the classes this teacher teaches. */
  Set<Long> studentUserIdsForTeacher(Long teacherId);
}
