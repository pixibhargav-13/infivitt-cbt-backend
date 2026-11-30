package com.infivitt.cbt.academic.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** The single institute profile row (id = 1, created by the schema migration). */
@Getter
@Setter
@Entity
@Table(name = "institute")
@EntityListeners(AuditingEntityListener.class)
public class InstituteEntity {

  public static final long SINGLETON_ID = 1L;

  @Id
  private Long id;

  @Column(nullable = false)
  private String name;

  private String city;
  private String code;
  private String session;
  private String address;
  private String phone;
  private String email;

  @Column(name = "logo_url")
  private String logoUrl;

  @LastModifiedDate
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;
}
