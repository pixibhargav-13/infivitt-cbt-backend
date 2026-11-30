package com.infivitt.cbt.usermanagement.db;

import com.infivitt.cbt.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "refresh_tokens")
public class RefreshTokenEntity extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private AppUserEntity user;

  /** SHA-256 of the raw token; the raw value only ever exists on the client. */
  @Column(name = "token_hash", nullable = false, unique = true)
  private String tokenHash;

  /** All tokens descended from one sign-in share a family; a replay revokes the family. */
  @Column(name = "family_id", nullable = false, length = 64)
  private String familyId;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(nullable = false)
  private boolean revoked;

  @Column(name = "user_agent", length = 500)
  private String userAgent;

  @Column(length = 64)
  private String ip;
}
