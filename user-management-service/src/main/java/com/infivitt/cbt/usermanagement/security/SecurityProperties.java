package com.infivitt.cbt.usermanagement.security;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

  /** Browser origins allowed to call the API (the CBT frontend). Never "*" in production. */
  private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:3000"));

  /** Failed sign-ins before the account is locked. */
  private int maxFailedLogins = 5;

  /** How long a locked account stays locked. */
  private long lockMinutes = 15;

  /** Sign-in attempts allowed per client IP per minute, across all accounts. */
  private int loginRequestsPerMinutePerIp = 30;

  /** Expose Swagger UI / OpenAPI docs. Turn off on the public internet if not needed. */
  private boolean apiDocsPublic = true;
}
