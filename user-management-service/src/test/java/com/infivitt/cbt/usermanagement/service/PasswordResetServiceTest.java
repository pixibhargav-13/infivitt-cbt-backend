package com.infivitt.cbt.usermanagement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestEntity;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestEntity.Status;
import com.infivitt.cbt.usermanagement.db.PasswordResetRequestRepository;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class PasswordResetServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
  private static final AuthenticatedUser ADMIN =
      new AuthenticatedUser(1L, "admin@school.in", "Admin", UserRole.ADMIN, null, null);

  private final PasswordResetRequestRepository requests = mock(PasswordResetRequestRepository.class);
  private final AppUserRepository users = mock(AppUserRepository.class);
  private final UserAccountService accounts = mock(UserAccountService.class);
  private final AppUserEntity student = new AppUserEntity();
  private PasswordResetService service;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    service = new PasswordResetService(
        requests, users, accounts, mock(ObjectProvider.class), Clock.fixed(NOW, ZoneOffset.UTC));
    student.setId(7L);
    student.setEmail("student@school.in");
    student.setRole(UserRole.STUDENT);
    student.setMustChangePassword(true);
    when(users.findByEmail("student@school.in")).thenReturn(Optional.of(student));
    when(accounts.require(7L)).thenReturn(student);
    when(accounts.resetPassword(7L, null)).thenReturn("Temp1234");
  }

  @Test
  void recordsARequestForAnActiveAccount() {
    service.request("Student@School.in", "127.0.0.1");
    verify(requests).save(any());
  }

  @Test
  void ignoresUnknownAndDisabledAccounts() {
    service.request("nobody@school.in", "127.0.0.1");
    student.setActive(false);
    service.request("student@school.in", "127.0.0.1");
    verify(requests, never()).save(any());
  }

  @Test
  void aLostTemporaryPasswordCanBeIssuedAgain() {
    PasswordResetRequestEntity r = resolved(NOW.minus(Duration.ofHours(1)));
    assertThat(service.resolve(ADMIN, 5L).temporaryPassword()).isEqualTo("Temp1234");
    assertThat(r.getResolvedAt()).isEqualTo(NOW);
  }

  @Test
  void notOnceItWasUsed() {
    resolved(NOW.minus(Duration.ofHours(1)));
    student.setLastLoginAt(NOW.minus(Duration.ofMinutes(30)));
    assertRefused();
  }

  @Test
  void notAfterADay() {
    resolved(NOW.minus(Duration.ofHours(25)));
    assertRefused();
  }

  @Test
  void notWhileANewerRequestIsWaiting() {
    resolved(NOW.minus(Duration.ofHours(1)));
    when(requests.existsByUserIdAndStatus(7L, Status.PENDING)).thenReturn(true);
    assertRefused();
  }

  private void assertRefused() {
    assertThatThrownBy(() -> service.resolve(ADMIN, 5L)).isInstanceOf(BusinessRuleException.class);
    verify(accounts, never()).resetPassword(any(), any());
  }

  private PasswordResetRequestEntity resolved(Instant at) {
    PasswordResetRequestEntity r = new PasswordResetRequestEntity();
    r.setId(5L);
    r.setUserId(7L);
    r.setStatus(Status.RESOLVED);
    r.setResolvedAt(at);
    when(requests.findById(5L)).thenReturn(Optional.of(r));
    return r;
  }
}
