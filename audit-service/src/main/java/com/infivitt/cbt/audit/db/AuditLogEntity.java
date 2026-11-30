package com.infivitt.cbt.audit.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Append-only; never updated, so no updated_at. */
@Getter
@Setter
@Entity
@Table(name = "audit_logs")
public class AuditLogEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "user_id")
  private Long userId;

  @Column(name = "user_email")
  private String userEmail;

  @Column(length = 20)
  private String role;

  @Column(nullable = false, length = 10)
  private String method;

  @Column(nullable = false, length = 1000)
  private String path;

  @Column(nullable = false)
  private int status;

  @Column(length = 64)
  private String ip;

  @Column(name = "user_agent", length = 500)
  private String userAgent;

  @Column(name = "duration_ms")
  private Long durationMs;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;
}
