package com.infivitt.cbt.usermanagement.api;

import com.infivitt.cbt.api.auth.PasswordResetApi;
import com.infivitt.cbt.api.auth.model.CredentialResponse;
import com.infivitt.cbt.api.auth.model.PasswordResetRequestResponse;
import com.infivitt.cbt.api.auth.model.PasswordResetStatus;
import com.infivitt.cbt.api.auth.model.UserRole;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestEntity;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import com.infivitt.cbt.usermanagement.service.PasswordResetService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class PasswordResetController implements PasswordResetApi {

  private final PasswordResetService service;

  @Override
  public ResponseEntity<List<PasswordResetRequestResponse>> listPasswordResetRequests(PasswordResetStatus status) {
    var domain = status == null ? null : PasswordResetRequestEntity.Status.valueOf(status.name());
    return ResponseEntity.ok(service.list(CurrentUser.get(), domain).stream().map(PasswordResetController::toResponse).toList());
  }

  @Override
  public ResponseEntity<CredentialResponse> resolvePasswordResetRequest(Long requestId) {
    PasswordResetService.Issued issued = service.resolve(CurrentUser.get(), requestId);
    return ResponseEntity.ok(new CredentialResponse()
        .userId(issued.user().getId())
        .login(issued.user().getEmail())
        .temporaryPassword(issued.temporaryPassword()));
  }

  @Override
  public ResponseEntity<Void> dismissPasswordResetRequest(Long requestId) {
    service.dismiss(CurrentUser.get(), requestId);
    return ResponseEntity.noContent().build();
  }

  private static PasswordResetRequestResponse toResponse(PasswordResetService.Item i) {
    return new PasswordResetRequestResponse()
        .id(i.request().getId())
        .userId(i.user().getId())
        .fullName(i.user().getFullName())
        .email(i.user().getEmail())
        .role(UserRole.fromValue(i.user().getRole().name()))
        .status(PasswordResetStatus.fromValue(i.request().getStatus().name()))
        .requestedAt(Times.toOffset(i.request().getCreatedAt()))
        .resolvedAt(Times.toOffset(i.request().getResolvedAt()))
        .resolvedBy(i.request().getResolvedByName())
        .canReissue(i.canReissue());
  }
}
