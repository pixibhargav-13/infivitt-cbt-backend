package com.infivitt.cbt.usermanagement.db;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUserEntity, Long> {

  @Query("select u from AppUserEntity u where lower(u.email) = lower(:email)")
  Optional<AppUserEntity> findByEmail(@Param("email") String email);

  @Query("select count(u) > 0 from AppUserEntity u where lower(u.email) = lower(:email) and u.id <> :excludeId")
  boolean emailTakenByOther(@Param("email") String email, @Param("excludeId") Long excludeId);

  boolean existsByRole(UserRole role);

  @Query(
      """
      select u from AppUserEntity u
      where (:role is null or u.role = :role)
        and (:q is null or lower(u.fullName) like :q or lower(u.email) like :q)
      order by u.fullName
      """)
  List<AppUserEntity> search(@Param("role") UserRole role, @Param("q") String likePattern);
}
