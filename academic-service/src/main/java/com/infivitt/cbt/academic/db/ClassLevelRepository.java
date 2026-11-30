package com.infivitt.cbt.academic.db;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassLevelRepository extends JpaRepository<ClassLevelEntity, Long> {

  @Query("select c from ClassLevelEntity c join fetch c.board order by c.board.name, c.name, c.stream")
  List<ClassLevelEntity> findAllWithBoard();

  @Query("select c from ClassLevelEntity c join fetch c.board where c.board.id = :boardId order by c.name, c.stream")
  List<ClassLevelEntity> findByBoardId(@Param("boardId") Long boardId);

  long countByBoardId(Long boardId);

  @Query("select c.board.id, count(c) from ClassLevelEntity c group by c.board.id")
  List<Object[]> countPerBoard();
}
