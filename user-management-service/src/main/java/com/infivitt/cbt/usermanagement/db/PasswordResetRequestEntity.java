package com.infivitt.cbt.usermanagement.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** A "forgot password" request raised from the sign-in page; {@code createdAt} is when it was asked. */
@Getter
@Setter
@Entity
@Table(name = "password_reset_requests")
public class PasswordResetRequestEntity extends BaseEntity {

  public enum Status {
    PENDING,
    RESOLVED,
    DISMISSED
  }

  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Status status = Status.PENDING;

  @Column(name = "request_ip", length = 64)
  private String requestIp;

  @Column(name = "resolved_at")
  private Instant resolvedAt;

  @Column(name = "resolved_by_user_id")
  private Long resolvedByUserId;

  @Column(name = "resolved_by_name")
  private String resolvedByName;
}
