package com.infivitt.cbt.usermanagement.security;

import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import javax.crypto.SecretKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

  static final String CLAIM_EMAIL = "email";
  static final String CLAIM_NAME = "name";
  static final String CLAIM_ROLE = "role";
  static final String CLAIM_TEACHER = "tid";
  static final String CLAIM_STUDENT = "sid";
  static final String CLAIM_TOKEN_VERSION = "tv";

  private final JwtProperties jwtProperties;
  private final Clock clock;
  private final SecureRandom secureRandom = new SecureRandom();
  private SecretKey key;

  /** Parsed token: who it is, plus the token version to check against the account. */
  public record ParsedToken(AuthenticatedUser user, int tokenVersion) {}

  @PostConstruct
  void init() {
    String secret = jwtProperties.getSecret();
    if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
      throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be at least 32 bytes");
    }
    key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
  }

  public long accessTokenTtlSeconds() {
    return jwtProperties.getAccessTokenTtlMinutes() * 60;
  }

  public long refreshTokenTtlSeconds() {
    return jwtProperties.getRefreshTokenTtlDays() * 24 * 60 * 60;
  }

  public String generateAccessToken(AppUserEntity user, Long teacherId, Long studentId) {
    Instant now = clock.instant();
    var builder =
        Jwts.builder()
            .issuer(jwtProperties.getIssuer())
            .subject(String.valueOf(user.getId()))
            .claim(CLAIM_EMAIL, user.getEmail())
            .claim(CLAIM_NAME, user.getFullName())
            .claim(CLAIM_ROLE, user.getRole().name())
            .claim(CLAIM_TOKEN_VERSION, user.getTokenVersion())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(accessTokenTtlSeconds())));
    if (teacherId != null) builder.claim(CLAIM_TEACHER, teacherId);
    if (studentId != null) builder.claim(CLAIM_STUDENT, studentId);
    return builder.signWith(key).compact();
  }

  /**
   * Verifies signature, issuer and expiry.
   *
   * @throws JwtException if the token is malformed, expired, or wrongly signed
   */
  public ParsedToken parseAccessToken(String token) {
    Claims claims =
        Jwts.parser()
            .verifyWith(key)
            .requireIssuer(jwtProperties.getIssuer())
            .clock(() -> Date.from(clock.instant()))
            .build()
            .parseSignedClaims(token)
            .getPayload();
    AuthenticatedUser user =
        new AuthenticatedUser(
            Long.valueOf(claims.getSubject()),
            claims.get(CLAIM_EMAIL, String.class),
            claims.get(CLAIM_NAME, String.class),
            UserRole.valueOf(claims.get(CLAIM_ROLE, String.class)),
            claims.get(CLAIM_TEACHER, Long.class),
            claims.get(CLAIM_STUDENT, Long.class));
    Integer tv = claims.get(CLAIM_TOKEN_VERSION, Integer.class);
    return new ParsedToken(user, tv == null ? 0 : tv);
  }

  /** A new opaque, high-entropy refresh token (the raw value handed to the client). */
  public String newOpaqueToken() {
    byte[] bytes = new byte[32];
    secureRandom.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** Refresh tokens are stored hashed so a database leak alone can't be replayed. */
  public String hash(String rawToken) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return Base64.getEncoder()
          .encodeToString(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }
}
