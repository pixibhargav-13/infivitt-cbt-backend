package com.infivitt.cbt.usermanagement.db;

public enum UserRole {
  ADMIN,
  TEACHER,
  STUDENT;

  /** Spring Security authority name, e.g. ROLE_TEACHER - what {@code hasRole('TEACHER')} checks. */
  public String authority() {
    return "ROLE_" + name();
  }
}
