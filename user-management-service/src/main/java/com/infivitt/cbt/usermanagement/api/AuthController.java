package com.infivitt.cbt.usermanagement.api;

import com.infivitt.cbt.api.auth.AuthenticationApi;
import com.infivitt.cbt.api.auth.model.AuthResponse;
import com.infivitt.cbt.api.auth.model.ChangePasswordRequest;
import com.infivitt.cbt.api.auth.model.CurrentUserResponse;
import com.infivitt.cbt.api.auth.model.ForgotPasswordRequest;
import com.infivitt.cbt.api.auth.model.LoginRequest;
import com.infivitt.cbt.api.auth.model.RefreshTokenRequest;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import com.infivitt.cbt.usermanagement.security.LoginRateLimiter;
import com.infivitt.cbt.usermanagement.service.AuthService;
import com.infivitt.cbt.usermanagement.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthController implements AuthenticationApi {

  private final AuthService authService;
  private final PasswordResetService passwordResets;
  private final LoginRateLimiter rateLimiter;
  private final HttpServletRequest request;

  @Override
  public ResponseEntity<AuthResponse> login(LoginRequest body) {
    rateLimiter.check(request.getRemoteAddr());
    UserRole role = body.getRole() == null ? null : UserRole.valueOf(body.getRole().name());
    return ResponseEntity.ok(authService.login(body.getLogin(), body.getPassword(), role, client()));
  }

  @Override
  public ResponseEntity<AuthResponse> refresh(RefreshTokenRequest body) {
    rateLimiter.check(request.getRemoteAddr());
    return ResponseEntity.ok(authService.refresh(body.getRefreshToken(), client()));
  }

  @Override
  public ResponseEntity<Void> logout(RefreshTokenRequest body) {
    authService.logout(body.getRefreshToken());
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<CurrentUserResponse> getCurrentUser() {
    return ResponseEntity.ok(authService.currentUser(CurrentUser.get()));
  }

  @Override
  public ResponseEntity<Void> changePassword(ChangePasswordRequest body) {
    authService.changePassword(CurrentUser.get(), body.getCurrentPassword(), body.getNewPassword());
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<Void> forgotPassword(ForgotPasswordRequest body) {
    rateLimiter.check(request.getRemoteAddr());
    UserRole role = body.getRole() == null ? null : UserRole.valueOf(body.getRole().name());
    passwordResets.request(body.getLogin(), role, request.getRemoteAddr());
    return ResponseEntity.noContent().build();
  }

  private AuthService.ClientInfo client() {
    return new AuthService.ClientInfo(request.getRemoteAddr(), request.getHeader("User-Agent"));
  }
}
