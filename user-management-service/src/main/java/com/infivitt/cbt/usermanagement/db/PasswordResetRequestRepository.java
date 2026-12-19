package com.infivitt.cbt.usermanagement.db;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetRequestRepository extends JpaRepository<PasswordResetRequestEntity, Long> {

  boolean existsByUserIdAndStatus(Long userId, PasswordResetRequestEntity.Status status);

  List<PasswordResetRequestEntity> findTop500ByStatusOrderByCreatedAtDesc(PasswordResetRequestEntity.Status status);

  List<PasswordResetRequestEntity> findByUserIdAndStatus(Long userId, PasswordResetRequestEntity.Status status);
}
