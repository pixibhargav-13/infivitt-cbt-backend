package com.infivitt.cbt.usermanagement.security;

import com.infivitt.cbt.usermanagement.db.UserRole;

/**
 * Principal in the security context, built from the access token's claims. {@code teacherId} /
 * {@code studentId} link the account to its academic profile and are fixed for the account's life,
 * so they are safe to carry in the token.
 */
public record AuthenticatedUser(
    Long userId, String email, String fullName, UserRole role, Long teacherId, Long studentId) {

  public boolean isAdmin() {
    return role == UserRole.ADMIN;
  }

  public boolean isTeacher() {
    return role == UserRole.TEACHER;
  }

  public boolean isStudent() {
    return role == UserRole.STUDENT;
  }
}
