package com.infivitt.cbt.academic.db;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoardRepository extends JpaRepository<BoardEntity, Long> {

  List<BoardEntity> findAllByOrderByNameAsc();

  @Query("select count(b) > 0 from BoardEntity b where lower(b.code) = lower(:code) and (:excludeId is null or b.id <> :excludeId)")
  boolean codeTaken(@Param("code") String code, @Param("excludeId") Long excludeId);
}
