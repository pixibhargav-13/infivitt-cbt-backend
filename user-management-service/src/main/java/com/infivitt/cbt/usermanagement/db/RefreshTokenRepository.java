package com.infivitt.cbt.usermanagement.db;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, Long> {

  @Query("select t from RefreshTokenEntity t join fetch t.user where t.tokenHash = :hash")
  Optional<RefreshTokenEntity> findByTokenHash(@Param("hash") String hash);

  @Modifying
  @Query("update RefreshTokenEntity t set t.revoked = true where t.familyId = :familyId and t.revoked = false")
  int revokeFamily(@Param("familyId") String familyId);

  @Modifying
  @Query("update RefreshTokenEntity t set t.revoked = true where t.user.id = :userId and t.revoked = false")
  int revokeAllForUser(@Param("userId") Long userId);

  @Modifying
  @Query("delete from RefreshTokenEntity t where t.expiresAt < :cutoff")
  int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
