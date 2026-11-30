package com.infivitt.cbt.audit.db;

import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {

  @Query(
      """
      select l from AuditLogEntity l
      where (:userId is null or l.userId = :userId)
        and (:q is null or lower(l.path) like :q or lower(l.userEmail) like :q)
        and l.createdAt >= :from
        and l.createdAt <= :to
      """)
  Page<AuditLogEntity> search(
      @Param("userId") Long userId,
      @Param("q") String likePattern,
      @Param("from") Instant from,
      @Param("to") Instant to,
      Pageable pageable);

  @Modifying
  @Query("delete from AuditLogEntity l where l.createdAt < :cutoff")
  int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
