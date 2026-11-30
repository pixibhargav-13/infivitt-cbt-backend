package com.infivitt.cbt.config;

import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.service.UserAccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * First boot on an empty database: creates the first admin so someone can sign in. Does nothing
 * once any admin exists. Without BOOTSTRAP_ADMIN_PASSWORD a random password is generated and
 * printed once to the log; either way it must be changed at first sign-in.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class BootstrapAdminRunner implements ApplicationRunner {

  private final AppUserRepository users;
  private final UserAccountService accounts;

  @Value("${app.bootstrap-admin.email:admin@infivitt.local}")
  private String email;

  @Value("${app.bootstrap-admin.password:}")
  private String password;

  @Value("${app.bootstrap-admin.full-name:Administrator}")
  private String fullName;

  @Override
  public void run(ApplicationArguments args) {
    if (users.existsByRole(UserRole.ADMIN)) return;
    UserAccountService.CreatedAccount created =
        accounts.createAccount(email, fullName, UserRole.ADMIN, Text.clean(password));
    if (created.generatedPassword() != null) {
      log.warn("Created first admin {} with generated password: {} (change it at first sign-in)",
          created.user().getEmail(), created.generatedPassword());
    } else {
      log.info("Created first admin {} (change the password at first sign-in)", created.user().getEmail());
    }
  }
}
