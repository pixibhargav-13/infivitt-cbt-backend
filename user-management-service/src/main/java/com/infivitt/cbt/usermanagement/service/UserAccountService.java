package com.infivitt.cbt.usermanagement.service;

import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.DuplicateValueException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import com.infivitt.cbt.usermanagement.db.RefreshTokenRepository;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.AccountStatusCache;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Account lifecycle. Other modules (academic) call this to create and maintain the accounts behind
 * teachers and students; admins call it through {@code UserController}.
 */
@Service
@RequiredArgsConstructor
public class UserAccountService {

  /** A created account plus the generated password, if one was generated (shown to the admin once). */
  public record CreatedAccount(AppUserEntity user, String generatedPassword) {}

  private final AppUserRepository users;
  private final RefreshTokenRepository refreshTokens;
  private final PasswordEncoder passwordEncoder;
  private final PasswordPolicy passwordPolicy;
  private final AccountStatusCache accountStatus;

  @Transactional
  public CreatedAccount createAccount(String email, String fullName, UserRole role, String rawPassword) {
    String normalized = requireEmail(email);
    if (users.findByEmail(normalized).isPresent()) {
      throw new DuplicateValueException("An account with email " + normalized + " already exists.");
    }
    String generated = null;
    String password = Text.clean(rawPassword);
    if (password == null) {
      generated = passwordPolicy.generate();
      password = generated;
    } else {
      passwordPolicy.validate(password);
    }
    AppUserEntity user = new AppUserEntity();
    user.setEmail(normalized);
    user.setFullName(requireName(fullName));
    user.setRole(role);
    user.setActive(true);
    user.setPasswordHash(passwordEncoder.encode(password));
    // A password someone else chose (generated or typed by the admin) is changed at first sign-in.
    user.setMustChangePassword(true);
    return new CreatedAccount(users.save(user), generated);
  }

  /**
   * Switches a removed person's account back on when they are added again. They get a new password;
   * the old one stays dead.
   */
  @Transactional
  public CreatedAccount restoreAccount(Long userId, String fullName, String rawPassword) {
    AppUserEntity user = require(userId);
    user.setFullName(requireName(fullName));
    String password = resetPassword(userId, rawPassword);
    setActive(userId, true);
    return new CreatedAccount(user, Text.clean(rawPassword) == null ? password : null);
  }

  @Transactional
  public void updateProfile(Long userId, String email, String fullName) {
    AppUserEntity user = require(userId);
    String normalized = requireEmail(email);
    if (users.emailTakenByOther(normalized, userId)) {
      throw new DuplicateValueException("An account with email " + normalized + " already exists.");
    }
    user.setEmail(normalized);
    user.setFullName(requireName(fullName));
  }

  @Transactional
  public AppUserEntity setActive(Long userId, boolean active) {
    AppUserEntity user = require(userId);
    if (user.isActive() != active) {
      user.setActive(active);
      if (!active) {
        user.bumpTokenVersion();
        refreshTokens.revokeAllForUser(userId);
      }
      accountStatus.evict(userId);
    }
    return user;
  }

  /** Sets a new password chosen by an admin, or generates one. Returns the password in clear (once). */
  @Transactional
  public String resetPassword(Long userId, String newPassword) {
    AppUserEntity user = require(userId);
    String password = Text.clean(newPassword);
    if (password == null) {
      password = passwordPolicy.generate();
    } else {
      passwordPolicy.validate(password);
    }
    user.setPasswordHash(passwordEncoder.encode(password));
    user.setMustChangePassword(true);
    user.setFailedLoginCount(0);
    user.setLockedUntil(null);
    user.bumpTokenVersion();
    refreshTokens.revokeAllForUser(userId);
    accountStatus.evict(userId);
    return password;
  }

  @Transactional(readOnly = true)
  public List<AppUserEntity> search(UserRole role, String q) {
    return users.search(role, Text.likePattern(q));
  }

  @Transactional(readOnly = true)
  public AppUserEntity require(Long userId) {
    return users.findById(userId).orElseThrow(() -> Exceptions.notFound("User", userId));
  }

  private static String requireEmail(String email) {
    String normalized = Text.lowerEmail(email);
    if (normalized == null || !normalized.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
      throw new BusinessRuleException("A valid email address is required.");
    }
    return normalized;
  }

  private static String requireName(String name) {
    String n = Text.clean(name);
    if (n == null) throw new BusinessRuleException("Name is required.");
    return n;
  }
}
