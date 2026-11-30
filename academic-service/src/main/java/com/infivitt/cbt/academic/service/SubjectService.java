package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.ChapterEntity;
import com.infivitt.cbt.academic.db.ClassLevelRepository;
import com.infivitt.cbt.academic.db.SubjectEntity;
import com.infivitt.cbt.academic.db.SubjectRepository;
import com.infivitt.cbt.academic.db.TeacherEntity;
import com.infivitt.cbt.academic.db.TeacherRepository;
import com.infivitt.cbt.academic.mapper.AcademicMapper;
import com.infivitt.cbt.academic.port.UsageCounts;
import com.infivitt.cbt.api.academic.model.ChapterDto;
import com.infivitt.cbt.api.academic.model.SubjectRequest;
import com.infivitt.cbt.api.academic.model.SubjectResponse;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.DuplicateValueException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SubjectService {

  private final SubjectRepository subjects;
  private final ClassLevelRepository classes;
  private final TeacherRepository teachers;
  private final UsageCounts usage;

  @Transactional(readOnly = true)
  public List<SubjectResponse> list(Long classId, Boolean mine) {
    List<SubjectEntity> list = subjects.findActiveByClass(classId);
    AuthenticatedUser me = CurrentUser.get();
    if (Boolean.TRUE.equals(mine) && me.isTeacher()) {
      Set<Long> own = teachers.findActive(me.teacherId()).map(TeacherEntity::getSubjectIds).orElse(Set.of());
      list = list.stream().filter(s -> own.contains(s.getId())).toList();
    }
    Map<Long, List<Long>> teachersBySubject = teachersBySubject();
    Map<Long, Long> questionCounts = usage.questionsBySubject();
    return list.stream()
        .map(s -> AcademicMapper.toResponse(
            s, teachersBySubject.getOrDefault(s.getId(), List.of()), questionCounts.getOrDefault(s.getId(), 0L)))
        .toList();
  }

  @Transactional(readOnly = true)
  public SubjectResponse get(Long id) {
    return toResponse(require(id));
  }

  @Transactional
  public SubjectResponse create(SubjectRequest req) {
    SubjectEntity s = new SubjectEntity();
    applyFields(s, req, null);
    syncChapters(s, req.getChapters());
    return toResponse(subjects.save(s));
  }

  @Transactional
  public SubjectResponse update(Long id, SubjectRequest req) {
    SubjectEntity s = require(id);
    applyFields(s, req, id);
    syncChapters(s, req.getChapters());
    return toResponse(s);
  }

  /** Soft delete: questions and past tests keep pointing at it; teachers lose the assignment. */
  @Transactional
  public void delete(Long id) {
    SubjectEntity s = require(id);
    s.setDeleted(true);
    for (TeacherEntity t : teachers.findBySubject(id)) t.getSubjectIds().remove(id);
  }

  @Transactional
  public SubjectResponse assignTeachers(Long subjectId, List<Long> teacherIds) {
    SubjectEntity s = require(subjectId);
    Set<Long> wanted = teacherIds == null ? Set.of() : new HashSet<>(teacherIds);
    for (Long tid : wanted) {
      TeacherEntity t = teachers.findActive(tid).orElseThrow(() -> Exceptions.notFound("Teacher", tid));
      t.getSubjectIds().add(subjectId);
    }
    for (TeacherEntity t : teachers.findBySubject(subjectId)) {
      if (!wanted.contains(t.getId())) t.getSubjectIds().remove(subjectId);
    }
    return toResponse(s);
  }

  private void applyFields(SubjectEntity s, SubjectRequest req, Long id) {
    String name = Text.clean(req.getName());
    String code = Text.clean(req.getCode());
    if (name == null || code == null) throw new BusinessRuleException("Subject name and code are required.");
    var cls = classes.findById(req.getClassId()).orElseThrow(() -> Exceptions.notFound("Class", req.getClassId()));
    if (subjects.codeTaken(cls.getId(), code, id)) {
      throw new DuplicateValueException("Subject code " + code + " is already used in this class.");
    }
    if (id != null && !s.getClassLevel().getId().equals(cls.getId()) && usage.subjectHasTests(id)) {
      throw new BusinessRuleException("Tests use this subject, so it can't be moved to another class.");
    }
    s.setClassLevel(cls);
    s.setName(name);
    s.setCode(code);
    s.setColor(Text.clean(req.getColor()));
  }

  /**
   * Chapters are matched by id. New ones (no id) are appended, missing ones removed - unless
   * questions are tagged to them, because a question must always sit in a chapter.
   */
  private void syncChapters(SubjectEntity s, List<ChapterDto> incoming) {
    if (incoming == null) return;
    Map<Long, ChapterEntity> existing = new HashMap<>();
    for (ChapterEntity c : s.getChapters()) existing.put(c.getId(), c);

    Set<Long> keep = new LinkedHashSet<>();
    for (ChapterDto dto : incoming) {
      if (dto.getId() != null) {
        if (!existing.containsKey(dto.getId())) {
          throw new BusinessRuleException("Chapter " + dto.getId() + " does not belong to this subject.");
        }
        keep.add(dto.getId());
      }
    }
    Set<Long> removed = new HashSet<>(existing.keySet());
    removed.removeAll(keep);
    long used = usage.questionsInChapters(removed);
    if (used > 0) {
      String names = removed.stream().map(existing::get).map(ChapterEntity::getName).collect(Collectors.joining(", "));
      throw new BusinessRuleException(
          "Can't remove " + names + ": " + used + " question(s) are tagged to it. Move or delete those questions first.");
    }

    List<ChapterEntity> ordered = new ArrayList<>();
    int position = 0;
    for (ChapterDto dto : incoming) {
      String name = Text.clean(dto.getName());
      if (name == null) throw new BusinessRuleException("Every chapter needs a name.");
      ChapterEntity c = dto.getId() == null ? new ChapterEntity() : existing.get(dto.getId());
      c.setSubject(s);
      c.setName(name);
      c.setPosition(position++);
      List<String> topics = new ArrayList<>();
      if (dto.getTopics() != null) {
        for (String t : dto.getTopics()) {
          String clean = Text.clean(t);
          if (clean != null && !topics.contains(clean)) topics.add(clean);
        }
      }
      c.setTopics(topics);
      ordered.add(c);
    }
    s.getChapters().clear();
    s.getChapters().addAll(ordered);
  }

  private Map<Long, List<Long>> teachersBySubject() {
    Map<Long, List<Long>> out = new HashMap<>();
    for (TeacherEntity t : teachers.search(null, null, null)) {
      for (Long sid : t.getSubjectIds()) out.computeIfAbsent(sid, k -> new ArrayList<>()).add(t.getId());
    }
    return out;
  }

  private SubjectResponse toResponse(SubjectEntity s) {
    List<Long> teacherIds = s.getId() == null ? List.of() : teachers.findBySubject(s.getId()).stream().map(TeacherEntity::getId).toList();
    return AcademicMapper.toResponse(s, teacherIds, usage.questionsBySubject().getOrDefault(s.getId(), 0L));
  }

  SubjectEntity require(Long id) {
    return subjects.findActive(id).orElseThrow(() -> Exceptions.notFound("Subject", id));
  }
}
