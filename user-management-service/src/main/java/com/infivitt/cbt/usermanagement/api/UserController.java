package com.infivitt.cbt.usermanagement.api;

import com.infivitt.cbt.api.auth.UserApi;
import com.infivitt.cbt.api.auth.model.CredentialResponse;
import com.infivitt.cbt.api.auth.model.ResetPasswordRequest;
import com.infivitt.cbt.api.auth.model.SetActiveRequest;
import com.infivitt.cbt.api.auth.model.UserResponse;
import com.infivitt.cbt.api.auth.model.UserRole;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import com.infivitt.cbt.usermanagement.service.PasswordResetService;
import com.infivitt.cbt.usermanagement.service.UserAccountService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserController implements UserApi {

  private final UserAccountService accounts;
  private final PasswordResetService passwordResets;

  @Override
  public ResponseEntity<List<UserResponse>> listUsers(UserRole role, String q) {
    var domainRole = role == null ? null : com.infivitt.cbt.usermanagement.db.UserRole.valueOf(role.name());
    return ResponseEntity.ok(accounts.search(domainRole, q).stream().map(UserController::toResponse).toList());
  }

  @Override
  public ResponseEntity<CredentialResponse> resetPassword(Long userId, ResetPasswordRequest body) {
    String password = passwordResets.resetDirectly(CurrentUser.get(), userId, body == null ? null : body.getNewPassword());
    AppUserEntity user = accounts.require(userId);
    return ResponseEntity.ok(
        new CredentialResponse().userId(userId).login(user.getEmail()).temporaryPassword(password));
  }

  @Override
  public ResponseEntity<UserResponse> setUserActive(Long userId, SetActiveRequest body) {
    if (!body.getActive() && userId.equals(CurrentUser.get().userId())) {
      throw new BusinessRuleException("You can't disable your own account.");
    }
    return ResponseEntity.ok(toResponse(accounts.setActive(userId, body.getActive())));
  }

  static UserResponse toResponse(AppUserEntity u) {
    return new UserResponse()
        .id(u.getId())
        .email(u.getEmail())
        .fullName(u.getFullName())
        .role(UserRole.fromValue(u.getRole().name()))
        .active(u.isActive())
        .mustChangePassword(u.isMustChangePassword())
        .lastLoginAt(Times.toOffset(u.getLastLoginAt()))
        .createdAt(Times.toOffset(u.getCreatedAt()));
  }
}
