package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.ClassLevelEntity;
import com.infivitt.cbt.academic.db.ClassLevelRepository;
import com.infivitt.cbt.academic.db.SubjectEntity;
import com.infivitt.cbt.academic.db.SubjectRepository;
import com.infivitt.cbt.academic.db.TeacherEntity;
import com.infivitt.cbt.academic.db.TeacherRepository;
import com.infivitt.cbt.academic.mapper.AcademicMapper;
import com.infivitt.cbt.academic.port.UsageCounts;
import com.infivitt.cbt.api.academic.model.Credential;
import com.infivitt.cbt.api.academic.model.TeacherCreatedResponse;
import com.infivitt.cbt.api.academic.model.TeacherRequest;
import com.infivitt.cbt.api.academic.model.TeacherResponse;
import com.infivitt.cbt.api.academic.model.TeacherStatus;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.DuplicateValueException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.service.UserAccountService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TeacherService {

  private final TeacherRepository teachers;
  private final SubjectRepository subjects;
  private final ClassLevelRepository classes;
  private final UserAccountService accounts;
  private final UsageCounts usage;
  private final Clock clock;

  @Transactional(readOnly = true)
  public List<TeacherResponse> list(String q, TeacherStatus status, Long subjectId) {
    TeacherEntity.Status st = status == null ? null : TeacherEntity.Status.valueOf(status.name());
    Map<Long, Long> questions = usage.questionsByTeacher();
    Map<Long, Long> tests = usage.testsByTeacher();
    return teachers.search(Text.likePattern(q), st, subjectId).stream()
        .map(t -> AcademicMapper.toResponse(t, questions.getOrDefault(t.getId(), 0L), tests.getOrDefault(t.getId(), 0L)))
        .toList();
  }

  @Transactional(readOnly = true)
  public TeacherResponse get(Long id) {
    return toResponse(require(id));
  }

  /** Someone who was removed earlier and is added again gets their old record back, history included. */
  @Transactional
  public TeacherCreatedResponse create(TeacherRequest req) {
    TeacherEntity t =
        Optional.ofNullable(Text.lowerEmail(req.getEmail())).flatMap(teachers::findDeletedByEmail).orElseGet(TeacherEntity::new);
    boolean restored = t.isDeleted();
    apply(t, req, t.getId());
    if (restored) {
      // The old employee id may have been given to someone else since. Checked while the row is still
      // marked deleted, because the unique index applies as soon as it isn't.
      if (teachers.empIdTaken(t.getEmpId(), t.getId())) t.setEmpId(nextEmpId());
      t.setDeleted(false);
      if (req.getStatus() == null) t.setStatus(TeacherEntity.Status.ACTIVE);
    }
    UserAccountService.CreatedAccount account =
        restored
            ? accounts.restoreAccount(t.getUserId(), t.getName(), req.getPassword())
            : accounts.createAccount(t.getEmail(), t.getName(), UserRole.TEACHER, req.getPassword());
    t.setUserId(account.user().getId());
    if (t.getEmpId() == null) t.setEmpId(nextEmpId());
    if (t.getJoinedAt() == null) t.setJoinedAt(LocalDate.now(clock));
    teachers.save(t);
    if (t.getStatus() == TeacherEntity.Status.INACTIVE) accounts.setActive(t.getUserId(), false);
    return new TeacherCreatedResponse()
        .teacher(toResponse(t))
        .credential(new Credential().userId(t.getUserId()).login(account.user().getEmail()).temporaryPassword(account.generatedPassword()));
  }

  @Transactional
  public TeacherResponse update(Long id, TeacherRequest req) {
    TeacherEntity t = require(id);
    apply(t, req, id);
    if (t.getEmpId() == null) t.setEmpId(nextEmpId());
    accounts.updateProfile(t.getUserId(), t.getEmail(), t.getName());
    accounts.setActive(t.getUserId(), t.getStatus() != TeacherEntity.Status.INACTIVE);
    return toResponse(t);
  }

  /** Soft delete: questions and tests keep their author; sign-in is disabled. */
  @Transactional
  public void delete(Long id) {
    TeacherEntity t = require(id);
    t.setDeleted(true);
    t.setStatus(TeacherEntity.Status.INACTIVE);
    t.getSubjectIds().clear();
    t.setClassTeacherClassId(null);
    t.setClassTeacherSection(null);
    accounts.setActive(t.getUserId(), false);
  }

  private void apply(TeacherEntity t, TeacherRequest req, Long id) {
    String name = Text.clean(req.getName());
    String email = Text.lowerEmail(req.getEmail());
    if (name == null || email == null) throw new BusinessRuleException("Teacher name and email are required.");
    String empId = Text.clean(req.getEmpId());
    if (empId != null && teachers.empIdTaken(empId, id)) {
      throw new DuplicateValueException("Employee id " + empId + " is already used.");
    }
    t.setName(name);
    t.setEmail(email);
    t.setPhone(Text.clean(req.getPhone()));
    if (empId != null) t.setEmpId(empId);
    t.setQualification(Text.clean(req.getQualification()));
    if (req.getStatus() != null) t.setStatus(TeacherEntity.Status.valueOf(req.getStatus().name()));
    if (req.getJoinedAt() != null) t.setJoinedAt(req.getJoinedAt());

    Set<Long> subjectIds = new HashSet<>(req.getSubjectIds() == null ? List.of() : req.getSubjectIds());
    List<SubjectEntity> found = subjectIds.isEmpty() ? List.of() : subjects.findActiveByIds(subjectIds);
    if (found.size() != subjectIds.size()) throw new BusinessRuleException("One or more subjects don't exist.");
    t.getSubjectIds().clear();
    t.getSubjectIds().addAll(subjectIds);

    if (req.getClassTeacherOf() == null || req.getClassTeacherOf().getClassId() == null) {
      t.setClassTeacherClassId(null);
      t.setClassTeacherSection(null);
    } else {
      Long classId = req.getClassTeacherOf().getClassId();
      ClassLevelEntity cls = classes.findById(classId).orElseThrow(() -> Exceptions.notFound("Class", classId));
      String section = Text.clean(req.getClassTeacherOf().getSection());
      if (section == null || !cls.getSections().contains(section.toUpperCase())) {
        throw new BusinessRuleException("Section " + section + " doesn't exist in " + cls.displayName() + ".");
      }
      t.setClassTeacherClassId(classId);
      t.setClassTeacherSection(section.toUpperCase());
    }
  }

  private String nextEmpId() {
    long n = teachers.maxId() + 1;
    String candidate;
    do {
      candidate = String.format("T-%04d", n++);
    } while (teachers.empIdTaken(candidate, null));
    return candidate;
  }

  private TeacherResponse toResponse(TeacherEntity t) {
    return AcademicMapper.toResponse(
        t, usage.questionsByTeacher().getOrDefault(t.getId(), 0L), usage.testsByTeacher().getOrDefault(t.getId(), 0L));
  }

  TeacherEntity require(Long id) {
    return teachers.findActive(id).orElseThrow(() -> Exceptions.notFound("Teacher", id));
  }
}
