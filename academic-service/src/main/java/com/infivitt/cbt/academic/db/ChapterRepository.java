package com.infivitt.cbt.academic.db;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChapterRepository extends JpaRepository<ChapterEntity, Long> {

  @Query("select c from ChapterEntity c where c.id in :ids")
  List<ChapterEntity> findByIds(@Param("ids") Collection<Long> ids);
}
