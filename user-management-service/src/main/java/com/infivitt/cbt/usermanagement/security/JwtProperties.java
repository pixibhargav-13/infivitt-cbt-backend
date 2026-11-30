package com.infivitt.cbt.usermanagement.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

  /** HMAC-SHA256 signing secret, at least 32 bytes. Must be overridden in every real environment. */
  private String secret;

  private String issuer = "infivitt-cbt";

  private long accessTokenTtlMinutes = 30;

  private long refreshTokenTtlDays = 7;
}
