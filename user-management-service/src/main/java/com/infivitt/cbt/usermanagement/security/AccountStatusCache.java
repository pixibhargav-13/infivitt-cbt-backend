package com.infivitt.cbt.usermanagement.security;

import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Whether an access token is still honoured: the account must be active and the token's version
 * must match the account's. Checked on every request, so the answer is cached briefly - during an
 * exam hundreds of students autosave every few seconds and this must not cost a query each time.
 * Changes made in this process evict immediately; the TTL bounds staleness across instances.
 */
@Component
@RequiredArgsConstructor
public class AccountStatusCache {

  private static final long TTL_MILLIS = 30_000;

  private record Entry(boolean active, int tokenVersion, long loadedAt) {}

  private final AppUserRepository users;
  private final Clock clock;
  private final Map<Long, Entry> cache = new ConcurrentHashMap<>();

  public boolean accepts(Long userId, int tokenVersion) {
    long now = clock.millis();
    Entry e = cache.get(userId);
    if (e == null || now - e.loadedAt() > TTL_MILLIS) {
      e = users.findById(userId)
          .map(u -> new Entry(u.isActive(), u.getTokenVersion(), now))
          .orElse(new Entry(false, -1, now));
      cache.put(userId, e);
    }
    return e.active() && e.tokenVersion() == tokenVersion;
  }

  public void evict(Long userId) {
    cache.remove(userId);
  }
}
