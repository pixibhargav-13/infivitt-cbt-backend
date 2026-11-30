package com.infivitt.cbt.usermanagement.service;

import com.infivitt.cbt.api.auth.model.AuthResponse;
import com.infivitt.cbt.api.auth.model.CurrentUserResponse;
import com.infivitt.cbt.common.exception.AccountLockedException;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.InvalidCredentialsException;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import com.infivitt.cbt.usermanagement.db.RefreshTokenEntity;
import com.infivitt.cbt.usermanagement.db.RefreshTokenRepository;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.AccountStatusCache;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.JwtTokenProvider;
import com.infivitt.cbt.usermanagement.security.SecurityProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

  private static final String BAD_CREDENTIALS = "Invalid email or password.";

  private final AppUserRepository users;
  private final RefreshTokenRepository refreshTokens;
  private final JwtTokenProvider tokens;
  private final PasswordEncoder passwordEncoder;
  private final PasswordPolicy passwordPolicy;
  private final SecurityProperties securityProperties;
  private final AccountStatusCache accountStatus;
  private final ObjectProvider<ProfileLinkResolver> profileLinks;
  private final Clock clock;

  /** Client details recorded on the refresh token. */
  public record ClientInfo(String ip, String userAgent) {}

  // noRollbackFor: the failed-attempt counter must be saved even though sign-in is refused.
  @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
  public AuthResponse login(String email, String password, UserRole expectedRole, ClientInfo client) {
    Optional<AppUserEntity> found = users.findByEmail(Text.lowerEmail(email) == null ? "" : Text.lowerEmail(email));
    if (found.isEmpty()) {
      // Spend the same time as a real check so response timing doesn't reveal which emails exist.
      passwordEncoder.matches(password, dummyHash());
      throw new InvalidCredentialsException(BAD_CREDENTIALS);
    }
    AppUserEntity user = found.get();
    Instant now = clock.instant();
    if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
      long minutes = Math.max(1, Duration.between(now, user.getLockedUntil()).toMinutes() + 1);
      throw new AccountLockedException(
          "Too many failed attempts. Try again in " + minutes + " minute" + (minutes == 1 ? "" : "s") + ".");
    }
    if (!passwordEncoder.matches(password, user.getPasswordHash())) {
      int failures = user.getFailedLoginCount() + 1;
      if (failures >= securityProperties.getMaxFailedLogins()) {
        user.setLockedUntil(now.plus(Duration.ofMinutes(securityProperties.getLockMinutes())));
        user.setFailedLoginCount(0);
        log.warn("Account {} locked after {} failed sign-ins", user.getId(), failures);
      } else {
        user.setFailedLoginCount(failures);
      }
      throw new InvalidCredentialsException(BAD_CREDENTIALS);
    }
    if (!user.isActive()) {
      throw new InvalidCredentialsException("This account is disabled. Contact the school office.");
    }
    if (expectedRole != null && user.getRole() != expectedRole) {
      throw new InvalidCredentialsException(
          "This is not a " + expectedRole.name().toLowerCase() + " account. Choose the right role and try again.");
    }
    user.setFailedLoginCount(0);
    user.setLockedUntil(null);
    user.setLastLoginAt(now);
    return issue(user, UUID.randomUUID().toString(), client);
  }

  // A replayed token revokes its family and must stay revoked, so this commits even on failure.
  @Transactional(noRollbackFor = InvalidCredentialsException.class)
  public AuthResponse refresh(String rawRefreshToken, ClientInfo client) {
    RefreshTokenEntity token =
        refreshTokens
            .findByTokenHash(tokens.hash(rawRefreshToken))
            .orElseThrow(() -> new InvalidCredentialsException("Session expired. Sign in again."));
    if (token.isRevoked()) {
      // A token that was already rotated is being presented again: someone has a copy. End every
      // session that descends from the same sign-in.
      refreshTokens.revokeFamily(token.getFamilyId());
      log.warn("Refresh token replay detected for user {}; family revoked", token.getUser().getId());
      throw new InvalidCredentialsException("Session expired. Sign in again.");
    }
    if (token.getExpiresAt().isBefore(clock.instant())) {
      throw new InvalidCredentialsException("Session expired. Sign in again.");
    }
    AppUserEntity user = token.getUser();
    if (!user.isActive()) {
      refreshTokens.revokeAllForUser(user.getId());
      throw new InvalidCredentialsException("This account is disabled. Contact the school office.");
    }
    token.setRevoked(true);
    return issue(user, token.getFamilyId(), client);
  }

  @Transactional
  public void logout(String rawRefreshToken) {
    refreshTokens.findByTokenHash(tokens.hash(rawRefreshToken)).ifPresent(t -> t.setRevoked(true));
  }

  @Transactional
  public void changePassword(AuthenticatedUser principal, String currentPassword, String newPassword) {
    AppUserEntity user =
        users.findById(principal.userId()).orElseThrow(() -> new InvalidCredentialsException("Not signed in"));
    if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
      throw new BusinessRuleException("Current password is incorrect.");
    }
    if (currentPassword.equals(newPassword)) {
      throw new BusinessRuleException("The new password must be different from the current one.");
    }
    passwordPolicy.validate(newPassword);
    user.setPasswordHash(passwordEncoder.encode(newPassword));
    user.setMustChangePassword(false);
    // Signs out every other device; the caller gets fresh tokens by signing in again.
    user.bumpTokenVersion();
    refreshTokens.revokeAllForUser(user.getId());
    accountStatus.evict(user.getId());
  }

  @Transactional(readOnly = true)
  public CurrentUserResponse currentUser(AuthenticatedUser principal) {
    AppUserEntity user =
        users.findById(principal.userId()).orElseThrow(() -> new InvalidCredentialsException("Not signed in"));
    return toCurrentUser(user);
  }

  /** Nightly: drop refresh tokens that expired more than a day ago. */
  @Scheduled(cron = "${app.jwt.cleanup-cron:0 30 2 * * *}")
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void purgeExpiredRefreshTokens() {
    int removed = refreshTokens.deleteExpiredBefore(clock.instant().minus(Duration.ofDays(1)));
    if (removed > 0) log.info("Purged {} expired refresh tokens", removed);
  }

  private volatile String dummyHash;

  private String dummyHash() {
    if (dummyHash == null) dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    return dummyHash;
  }

  private AuthResponse issue(AppUserEntity user, String familyId, ClientInfo client) {
    CurrentUserResponse me = toCurrentUser(user);
    String raw = tokens.newOpaqueToken();
    RefreshTokenEntity refresh = new RefreshTokenEntity();
    refresh.setUser(user);
    refresh.setTokenHash(tokens.hash(raw));
    refresh.setFamilyId(familyId);
    refresh.setExpiresAt(clock.instant().plusSeconds(tokens.refreshTokenTtlSeconds()));
    if (client != null) {
      refresh.setIp(Text.truncate(client.ip(), 64));
      refresh.setUserAgent(Text.truncate(client.userAgent(), 500));
    }
    refreshTokens.save(refresh);

    return new AuthResponse()
        .accessToken(tokens.generateAccessToken(user, me.getTeacherId(), me.getStudentId()))
        .refreshToken(raw)
        .tokenType("Bearer")
        .expiresIn(tokens.accessTokenTtlSeconds())
        .user(me);
  }

  private CurrentUserResponse toCurrentUser(AppUserEntity user) {
    ProfileLinkResolver links = profileLinks.getIfAvailable();
    Long teacherId = user.getRole() == UserRole.TEACHER && links != null ? links.teacherIdForUser(user.getId()) : null;
    Long studentId = user.getRole() == UserRole.STUDENT && links != null ? links.studentIdForUser(user.getId()) : null;
    return new CurrentUserResponse()
        .id(user.getId())
        .email(user.getEmail())
        .fullName(user.getFullName())
        .role(com.infivitt.cbt.api.auth.model.UserRole.fromValue(user.getRole().name()))
        .teacherId(teacherId)
        .studentId(studentId)
        .mustChangePassword(user.isMustChangePassword())
        .lastLoginAt(Times.toOffset(user.getLastLoginAt()));
  }
}
