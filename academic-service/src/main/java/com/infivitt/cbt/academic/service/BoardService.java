package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.BoardEntity;
import com.infivitt.cbt.academic.db.BoardRepository;
import com.infivitt.cbt.academic.db.ClassLevelEntity;
import com.infivitt.cbt.academic.db.ClassLevelRepository;
import com.infivitt.cbt.academic.db.StudentRepository;
import com.infivitt.cbt.academic.mapper.AcademicMapper;
import com.infivitt.cbt.api.academic.model.BoardRequest;
import com.infivitt.cbt.api.academic.model.BoardResponse;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.DuplicateValueException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.util.Text;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BoardService {

  private final BoardRepository boards;
  private final ClassLevelRepository classes;
  private final StudentRepository students;

  @Transactional(readOnly = true)
  public List<BoardResponse> list() {
    Map<Long, Long> classCount = AcademicLookup.toCountMap(classes.countPerBoard());
    Map<Long, Long> studentsPerClass = AcademicLookup.toCountMap(students.countPerClass());
    Map<Long, Long> studentCount = new HashMap<>();
    for (ClassLevelEntity c : classes.findAllWithBoard()) {
      studentCount.merge(c.getBoard().getId(), studentsPerClass.getOrDefault(c.getId(), 0L), Long::sum);
    }
    return boards.findAllByOrderByNameAsc().stream()
        .map(b -> AcademicMapper.toResponse(b, classCount.getOrDefault(b.getId(), 0L), studentCount.getOrDefault(b.getId(), 0L)))
        .toList();
  }

  @Transactional(readOnly = true)
  public BoardResponse get(Long id) {
    return toResponse(require(id));
  }

  @Transactional
  public BoardResponse create(BoardRequest req) {
    BoardEntity b = new BoardEntity();
    apply(b, req, null);
    return toResponse(boards.save(b));
  }

  @Transactional
  public BoardResponse update(Long id, BoardRequest req) {
    BoardEntity b = require(id);
    apply(b, req, id);
    return toResponse(b);
  }

  @Transactional
  public void delete(Long id) {
    BoardEntity b = require(id);
    if (classes.countByBoardId(id) > 0) {
      throw new BusinessRuleException("Remove the classes under " + b.getCode() + " before deleting the board.");
    }
    boards.delete(b);
  }

  private void apply(BoardEntity b, BoardRequest req, Long id) {
    String name = Text.clean(req.getName());
    String code = Text.clean(req.getCode());
    if (name == null || code == null) throw new BusinessRuleException("Board name and code are required.");
    if (boards.codeTaken(code, id)) throw new DuplicateValueException("A board with code " + code + " already exists.");
    b.setName(name);
    b.setCode(code.toUpperCase());
    b.setDescription(Text.clean(req.getDescription()));
    b.setMedium(Text.clean(req.getMedium()));
    b.setColor(Text.clean(req.getColor()));
  }

  private BoardResponse toResponse(BoardEntity b) {
    long classCount = classes.countByBoardId(b.getId());
    long studentCount =
        classes.findByBoardId(b.getId()).stream().mapToLong(c -> students.countActiveByClass(c.getId())).sum();
    return AcademicMapper.toResponse(b, classCount, studentCount);
  }

  BoardEntity require(Long id) {
    return boards.findById(id).orElseThrow(() -> Exceptions.notFound("Board", id));
  }
}
