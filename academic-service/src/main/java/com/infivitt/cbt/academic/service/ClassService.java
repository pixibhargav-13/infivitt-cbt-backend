package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.BoardRepository;
import com.infivitt.cbt.academic.db.ClassLevelEntity;
import com.infivitt.cbt.academic.db.ClassLevelRepository;
import com.infivitt.cbt.academic.db.StudentRepository;
import com.infivitt.cbt.academic.db.SubjectRepository;
import com.infivitt.cbt.academic.db.TeacherRepository;
import com.infivitt.cbt.academic.mapper.AcademicMapper;
import com.infivitt.cbt.academic.port.UsageCounts;
import com.infivitt.cbt.api.academic.model.ClassRequest;
import com.infivitt.cbt.api.academic.model.ClassResponse;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.util.Text;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ClassService {

  private final ClassLevelRepository classes;
  private final BoardRepository boards;
  private final StudentRepository students;
  private final SubjectRepository subjects;
  private final TeacherRepository teachers;
  private final UsageCounts usage;

  @Transactional(readOnly = true)
  public List<ClassResponse> list(Long boardId) {
    Map<Long, Long> counts = AcademicLookup.toCountMap(students.countPerClass());
    List<ClassLevelEntity> list = boardId == null ? classes.findAllWithBoard() : classes.findByBoardId(boardId);
    return list.stream().map(c -> AcademicMapper.toResponse(c, counts.getOrDefault(c.getId(), 0L))).toList();
  }

  @Transactional(readOnly = true)
  public ClassResponse get(Long id) {
    ClassLevelEntity c = require(id);
    return AcademicMapper.toResponse(c, students.countActiveByClass(id));
  }

  @Transactional
  public ClassResponse create(ClassRequest req) {
    ClassLevelEntity c = new ClassLevelEntity();
    apply(c, req);
    return AcademicMapper.toResponse(classes.save(c), 0);
  }

  @Transactional
  public ClassResponse update(Long id, ClassRequest req) {
    ClassLevelEntity c = require(id);
    Set<String> removed = new LinkedHashSet<>(c.getSections());
    List<String> incoming = sections(req.getSections());
    removed.removeAll(incoming);
    if (!removed.isEmpty() && students.countInSections(id, removed) > 0) {
      throw new BusinessRuleException(
          "Section " + String.join(", ", removed) + " still has students. Move them before removing the section.");
    }
    apply(c, req);
    return AcademicMapper.toResponse(c, students.countActiveByClass(id));
  }

  @Transactional
  public void delete(Long id) {
    ClassLevelEntity c = require(id);
    if (students.countActiveByClass(id) > 0) {
      throw new BusinessRuleException("This class still has students. Move or remove them first.");
    }
    if (subjects.countActiveByClass(id) > 0) {
      throw new BusinessRuleException("This class still has subjects. Remove them first.");
    }
    if (usage.classHasTests(id)) {
      throw new BusinessRuleException("Tests have been set for this class, so it can't be deleted.");
    }
    if (teachers.isClassTeacherOfClass(id)) {
      throw new BusinessRuleException("A teacher is class teacher of this class. Change that first.");
    }
    classes.delete(c);
  }

  private void apply(ClassLevelEntity c, ClassRequest req) {
    String name = Text.clean(req.getName());
    if (name == null) throw new BusinessRuleException("Class name is required.");
    List<String> sections = sections(req.getSections());
    if (sections.isEmpty()) throw new BusinessRuleException("A class needs at least one section.");
    int semesters = req.getSemesters() == null ? 2 : req.getSemesters();
    if (semesters < 1 || semesters > 4) throw new BusinessRuleException("Semesters must be between 1 and 4.");
    c.setBoard(boards.findById(req.getBoardId()).orElseThrow(() -> Exceptions.notFound("Board", req.getBoardId())));
    c.setName(name);
    c.setStream(req.getStream() == null ? null : ClassLevelEntity.Stream.valueOf(req.getStream().name()));
    c.setSemesters(semesters);
    c.getSections().clear();
    c.getSections().addAll(sections);
  }

  /** Trimmed, upper-cased, de-duplicated, order kept. */
  private static List<String> sections(List<String> raw) {
    Set<String> out = new LinkedHashSet<>();
    if (raw != null) {
      for (String s : raw) {
        String c = Text.clean(s);
        if (c != null) out.add(c.toUpperCase());
      }
    }
    return new ArrayList<>(out);
  }

  ClassLevelEntity require(Long id) {
    return classes.findById(id).orElseThrow(() -> Exceptions.notFound("Class", id));
  }
}
