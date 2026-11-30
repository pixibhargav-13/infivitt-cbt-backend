package com.infivitt.cbt.audit.api;

import com.infivitt.cbt.api.audit.AuditApi;
import com.infivitt.cbt.api.audit.model.AuditLogPage;
import com.infivitt.cbt.audit.service.AuditService;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController implements AuditApi {

  private final AuditService service;

  @Override
  public ResponseEntity<AuditLogPage> listAuditLogs(
      Long userId, String q, OffsetDateTime from, OffsetDateTime to, Integer page, Integer size) {
    return ResponseEntity.ok(service.search(userId, q, from, to, page, size));
  }
}
