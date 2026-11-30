package com.infivitt.cbt.audit.service;

import com.infivitt.cbt.api.audit.model.AuditLogEntry;
import com.infivitt.cbt.api.audit.model.AuditLogPage;
import com.infivitt.cbt.audit.db.AuditLogEntity;
import com.infivitt.cbt.audit.db.AuditLogRepository;
import com.infivitt.cbt.common.util.Pages;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

  private final AuditLogRepository repository;
  private final Clock clock;

  @Value("${app.audit.retention-days:365}")
  private int retentionDays;

  /** Written off the request thread so auditing never slows down (or fails) the request itself. */
  @Async
  @Transactional
  public void record(AuditLogEntity entry) {
    try {
      repository.save(entry);
    } catch (RuntimeException e) {
      log.warn("Could not write audit entry for {} {}: {}", entry.getMethod(), entry.getPath(), e.getMessage());
    }
  }

  @Transactional(readOnly = true)
  public AuditLogPage search(Long userId, String q, OffsetDateTime from, OffsetDateTime to, Integer page, Integer size) {
    Page<AuditLogEntity> result =
        repository.search(
            userId,
            Text.likePattern(q),
            from == null ? java.time.Instant.EPOCH : Times.toInstant(from),
            to == null ? clock.instant().plus(Duration.ofDays(1)) : Times.toInstant(to),
            Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    return new AuditLogPage()
        .items(result.getContent().stream().map(AuditService::toEntry).toList())
        .page(result.getNumber())
        .size(result.getSize())
        .totalItems(result.getTotalElements())
        .totalPages(result.getTotalPages());
  }

  @Scheduled(cron = "${app.audit.cleanup-cron:0 0 3 * * *}")
  @Transactional
  public void purgeOld() {
    int removed = repository.deleteOlderThan(clock.instant().minus(Duration.ofDays(retentionDays)));
    if (removed > 0) log.info("Purged {} audit entries older than {} days", removed, retentionDays);
  }

  private static AuditLogEntry toEntry(AuditLogEntity e) {
    return new AuditLogEntry()
        .id(e.getId())
        .userId(e.getUserId())
        .userEmail(e.getUserEmail())
        .role(e.getRole())
        .method(e.getMethod())
        .path(e.getPath())
        .status(e.getStatus())
        .ip(e.getIp())
        .userAgent(e.getUserAgent())
        .durationMs(e.getDurationMs())
        .createdAt(Times.toOffset(e.getCreatedAt()));
  }
}
