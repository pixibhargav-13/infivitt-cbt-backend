package com.infivitt.cbt.usermanagement.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.UserRole;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

  private static JwtTokenProvider provider(Clock clock, String secret) {
    JwtProperties p = new JwtProperties();
    p.setSecret(secret);
    p.setAccessTokenTtlMinutes(30);
    JwtTokenProvider t = new JwtTokenProvider(p, clock);
    t.init();
    return t;
  }

  private static AppUserEntity user() {
    AppUserEntity u = new AppUserEntity();
    u.setId(7L);
    u.setEmail("s@x.in");
    u.setFullName("Stu Dent");
    u.setRole(UserRole.STUDENT);
    u.setTokenVersion(3);
    return u;
  }

  @Test
  void roundTripCarriesProfileLinksAndVersion() {
    Clock now = Clock.systemUTC();
    JwtTokenProvider t = provider(now, "0123456789abcdef0123456789abcdef");
    var parsed = t.parseAccessToken(t.generateAccessToken(user(), null, 55L));
    assertThat(parsed.user().userId()).isEqualTo(7L);
    assertThat(parsed.user().role()).isEqualTo(UserRole.STUDENT);
    assertThat(parsed.user().studentId()).isEqualTo(55L);
    assertThat(parsed.user().teacherId()).isNull();
    assertThat(parsed.tokenVersion()).isEqualTo(3);
  }

  @Test
  void expiredAndForeignTokensAreRejected() {
    Instant issued = Instant.parse("2026-01-01T00:00:00Z");
    JwtTokenProvider t = provider(Clock.fixed(issued, ZoneOffset.UTC), "0123456789abcdef0123456789abcdef");
    String token = t.generateAccessToken(user(), null, 1L);

    JwtTokenProvider later = provider(Clock.fixed(issued.plus(Duration.ofMinutes(31)), ZoneOffset.UTC), "0123456789abcdef0123456789abcdef");
    assertThatThrownBy(() -> later.parseAccessToken(token)).isInstanceOf(JwtException.class);

    JwtTokenProvider other = provider(Clock.fixed(issued, ZoneOffset.UTC), "ffffffffffffffffffffffffffffffff");
    assertThatThrownBy(() -> other.parseAccessToken(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void shortSecretRefusesToStart() {
    assertThatThrownBy(() -> provider(Clock.systemUTC(), "short")).isInstanceOf(IllegalStateException.class);
  }
}
