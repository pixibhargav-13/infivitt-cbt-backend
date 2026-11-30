package com.infivitt.cbt.usermanagement.security;

import com.infivitt.cbt.common.exception.AccountLockedException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Fixed one-minute window of sign-in attempts per client IP. Complements the per-account lockout:
 * that stops guessing one password, this stops spraying one password across many accounts.
 * In-memory, so it is per instance - enough for a single node; put a gateway limit in front when
 * scaling out.
 */
@Component
@RequiredArgsConstructor
public class LoginRateLimiter {

  private record Window(long minute, AtomicInteger count) {}

  private final SecurityProperties properties;
  private final Clock clock;
  private final Map<String, Window> windows = new ConcurrentHashMap<>();

  public void check(String ip) {
    if (ip == null) return;
    long minute = clock.millis() / 60_000;
    Window w = windows.compute(ip, (k, old) -> old == null || old.minute() != minute ? new Window(minute, new AtomicInteger()) : old);
    if (w.count().incrementAndGet() > properties.getLoginRequestsPerMinutePerIp()) {
      throw new AccountLockedException("Too many sign-in attempts. Wait a minute and try again.");
    }
    if (windows.size() > 50_000) {
      windows.entrySet().removeIf(e -> e.getValue().minute() != minute);
    }
  }
}
