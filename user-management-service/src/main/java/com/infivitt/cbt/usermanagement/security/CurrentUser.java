package com.infivitt.cbt.usermanagement.security;

import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.exception.InvalidCredentialsException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Access to the signed-in user from any layer. */
public final class CurrentUser {

  private CurrentUser() {}

  public static Optional<AuthenticatedUser> find() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
      return Optional.of(user);
    }
    return Optional.empty();
  }

  public static AuthenticatedUser get() {
    return find().orElseThrow(() -> new InvalidCredentialsException("Not signed in"));
  }

  /** The caller's teacher id; refuses anyone who is not a teacher. */
  public static Long requireTeacherId() {
    AuthenticatedUser u = get();
    if (!u.isTeacher() || u.teacherId() == null) {
      throw new ForbiddenOperationException("Only teachers can do this");
    }
    return u.teacherId();
  }

  /** The caller's student id; refuses anyone who is not a student. */
  public static Long requireStudentId() {
    AuthenticatedUser u = get();
    if (!u.isStudent() || u.studentId() == null) {
      throw new ForbiddenOperationException("Only students can do this");
    }
    return u.studentId();
  }
}
