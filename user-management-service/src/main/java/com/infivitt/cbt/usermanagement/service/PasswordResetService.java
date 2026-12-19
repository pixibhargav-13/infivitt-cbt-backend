package com.infivitt.cbt.usermanagement.service;

import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestEntity;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestEntity.Status;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestRepository;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Forgot password without email. The user raises a request from the sign-in page; an admin - or, for
 * a student, a teacher of that student's class - issues a temporary password and hands it over.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

  /** A request together with the account it is for. */
  public record Item(PasswordResetRequestEntity request, AppUserEntity user) {}

  /** The temporary password issued for a request (shown to the staff member once). */
  public record Issued(AppUserEntity user, String temporaryPassword) {}

  private final PasswordResetRequestRepository requests;
  private final AppUserRepository users;
  private final UserAccountService accounts;
  private final ObjectProvider<PasswordResetScope> scope;
  private final Clock clock;

  /**
   * Records a request if the email belongs to an active account of the chosen role. Says nothing to
   * the caller either way, so the sign-in page can't be used to find out which emails exist.
   */
  @Transactional
  public void request(String email, UserRole expectedRole, String ip) {
    String normalized = Text.lowerEmail(email);
    if (normalized == null) return;
    Optional<AppUserEntity> found = users.findByEmail(normalized);
    if (found.isEmpty()) return;
    AppUserEntity user = found.get();
    if (!user.isActive() || (expectedRole != null && user.getRole() != expectedRole)) return;
    if (requests.existsByUserIdAndStatus(user.getId(), Status.PENDING)) return;
    PasswordResetRequestEntity r = new PasswordResetRequestEntity();
    r.setUserId(user.getId());
    r.setRequestIp(Text.truncate(ip, 64));
    requests.save(r);
    log.info("Password reset requested for user {}", user.getId());
  }

  @Transactional(readOnly = true)
  public List<Item> list(AuthenticatedUser me, Status status) {
    List<PasswordResetRequestEntity> rows =
        requests.findTop500ByStatusOrderByCreatedAtDesc(status == null ? Status.PENDING : status);
    if (rows.isEmpty()) return List.of();
    Map<Long, AppUserEntity> byId =
        users.findAllById(rows.stream().map(PasswordResetRequestEntity::getUserId).collect(Collectors.toSet()))
            .stream().collect(Collectors.toMap(AppUserEntity::getId, Function.identity()));
    Set<Long> mine = me.isAdmin() ? null : teacherStudents(me);
    return rows.stream()
        .filter(r -> byId.containsKey(r.getUserId()))
        .map(r -> new Item(r, byId.get(r.getUserId())))
        .filter(i -> mine == null || (i.user().getRole() == UserRole.STUDENT && mine.contains(i.user().getId())))
        .toList();
  }

  @Transactional
  public Issued resolve(AuthenticatedUser me, Long requestId) {
    PasswordResetRequestEntity r = requireOpen(me, requestId);
    String password = accounts.resetPassword(r.getUserId(), null);
    close(r, me, Status.RESOLVED);
    return new Issued(accounts.require(r.getUserId()), password);
  }

  @Transactional
  public void dismiss(AuthenticatedUser me, Long requestId) {
    close(requireOpen(me, requestId), me, Status.DISMISSED);
  }

  private PasswordResetRequestEntity requireOpen(AuthenticatedUser me, Long requestId) {
    PasswordResetRequestEntity r =
        requests.findById(requestId).orElseThrow(() -> Exceptions.notFound("Password reset request", requestId));
    AppUserEntity user = accounts.require(r.getUserId());
    if (!me.isAdmin() && !(user.getRole() == UserRole.STUDENT && teacherStudents(me).contains(user.getId()))) {
      throw new ForbiddenOperationException("You can only reset passwords for students of your own classes.");
    }
    if (r.getStatus() != Status.PENDING) {
      throw new BusinessRuleException("This request has already been handled.");
    }
    return r;
  }

  private void close(PasswordResetRequestEntity r, AuthenticatedUser me, Status status) {
    r.setStatus(status);
    r.setResolvedAt(clock.instant());
    r.setResolvedByUserId(me.userId());
    r.setResolvedByName(me.fullName());
  }

  private Set<Long> teacherStudents(AuthenticatedUser me) {
    PasswordResetScope s = scope.getIfAvailable();
    return s == null || !me.isTeacher() || me.teacherId() == null ? Set.of() : s.studentUserIdsForTeacher(me.teacherId());
  }
}
