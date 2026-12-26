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
import java.time.Duration;
import java.util.HashSet;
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

  /** How long after a reset staff may issue another temporary password without a new request. */
  static final Duration REISSUE_WINDOW = Duration.ofHours(24);

  /**
   * A request together with the account it is for. {@code canReissue}: already answered, but the
   * temporary password was never used, so a lost one can be replaced.
   */
  public record Item(PasswordResetRequestEntity request, AppUserEntity user, boolean canReissue) {}

  /** The temporary password issued for a request (shown to the staff member once). */
  public record Issued(AppUserEntity user, String temporaryPassword) {}

  private final PasswordResetRequestRepository requests;
  private final AppUserRepository users;
  private final UserAccountService accounts;
  private final ObjectProvider<PasswordResetScope> scope;
  private final Clock clock;

  /**
   * Records a request if the email belongs to an active account. Says nothing to the caller either
   * way, so the sign-in page can't be used to find out which emails exist. For the same reason the
   * portal chosen there is not checked: a student who left it on "Teacher" could not be told, and
   * their request would silently never arrive.
   */
  @Transactional
  public void request(String email, String ip) {
    String normalized = Text.lowerEmail(email);
    if (normalized == null) return;
    Optional<AppUserEntity> found = users.findByEmail(normalized);
    if (found.isEmpty()) return;
    AppUserEntity user = found.get();
    if (!user.isActive()) return;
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
    // Newest first, so only a person's latest answered request can be reissued.
    Set<Long> seen = new HashSet<>();
    return rows.stream()
        // A removed or disabled account can't use a new password.
        .filter(r -> byId.containsKey(r.getUserId()) && byId.get(r.getUserId()).isActive())
        .map(r -> {
          AppUserEntity user = byId.get(r.getUserId());
          return new Item(r, user, seen.add(user.getId()) && canReissue(r, user));
        })
        .filter(i -> mine == null || (i.user().getRole() == UserRole.STUDENT && mine.contains(i.user().getId())))
        .toList();
  }

  /** Issues a temporary password: for an open request, or again when the last one was lost unused. */
  @Transactional
  public Issued resolve(AuthenticatedUser me, Long requestId) {
    PasswordResetRequestEntity r = requireMine(me, requestId);
    if (r.getStatus() != Status.PENDING && !canReissue(r, accounts.require(r.getUserId()))) throw alreadyHandled();
    String password = accounts.resetPassword(r.getUserId(), null);
    close(r, me, Status.RESOLVED);
    return new Issued(accounts.require(r.getUserId()), password);
  }

  /** An admin resets an account without a request; one that was waiting is answered by this too. */
  @Transactional
  public String resetDirectly(AuthenticatedUser admin, Long userId, String newPassword) {
    String password = accounts.resetPassword(userId, newPassword);
    requests.findByUserIdAndStatus(userId, Status.PENDING).forEach(r -> close(r, admin, Status.RESOLVED));
    return password;
  }

  @Transactional
  public void dismiss(AuthenticatedUser me, Long requestId) {
    PasswordResetRequestEntity r = requireMine(me, requestId);
    if (r.getStatus() != Status.PENDING) throw alreadyHandled();
    close(r, me, Status.DISMISSED);
  }

  /** Reset recently, not signed in with the temporary password yet, and no newer request waiting. */
  private boolean canReissue(PasswordResetRequestEntity r, AppUserEntity user) {
    return r.getStatus() == Status.RESOLVED
        && r.getResolvedAt() != null
        && r.getResolvedAt().isAfter(clock.instant().minus(REISSUE_WINDOW))
        && user.isActive()
        && user.isMustChangePassword()
        && (user.getLastLoginAt() == null || user.getLastLoginAt().isBefore(r.getResolvedAt()))
        && !requests.existsByUserIdAndStatus(user.getId(), Status.PENDING);
  }

  private static BusinessRuleException alreadyHandled() {
    return new BusinessRuleException("This request has already been handled.");
  }

  private PasswordResetRequestEntity requireMine(AuthenticatedUser me, Long requestId) {
    PasswordResetRequestEntity r =
        requests.findById(requestId).orElseThrow(() -> Exceptions.notFound("Password reset request", requestId));
    AppUserEntity user = accounts.require(r.getUserId());
    if (!me.isAdmin() && !(user.getRole() == UserRole.STUDENT && teacherStudents(me).contains(user.getId()))) {
      throw new ForbiddenOperationException("You can only reset passwords for students of your own classes.");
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
