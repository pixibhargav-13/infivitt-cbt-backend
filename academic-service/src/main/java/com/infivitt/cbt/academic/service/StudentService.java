package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.ClassLevelEntity;
import com.infivitt.cbt.academic.db.ClassLevelRepository;
import com.infivitt.cbt.academic.db.StudentEntity;
import com.infivitt.cbt.academic.db.StudentRepository;
import com.infivitt.cbt.academic.mapper.AcademicMapper;
import com.infivitt.cbt.api.academic.model.Credential;
import com.infivitt.cbt.api.academic.model.ImportRowError;
import com.infivitt.cbt.api.academic.model.StudentCreatedResponse;
import com.infivitt.cbt.api.academic.model.StudentImportResponse;
import com.infivitt.cbt.api.academic.model.StudentPage;
import com.infivitt.cbt.api.academic.model.StudentRequest;
import com.infivitt.cbt.api.academic.model.StudentResponse;
import com.infivitt.cbt.api.academic.model.StudentStatus;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.DuplicateValueException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.common.util.Pages;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import com.infivitt.cbt.usermanagement.service.UserAccountService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class StudentService {

  private final StudentRepository students;
  private final ClassLevelRepository classes;
  private final UserAccountService accounts;
  private final PlatformTransactionManager transactionManager;

  @Transactional(readOnly = true)
  public StudentPage list(Long classId, String section, StudentStatus status, String q, Integer page, Integer size) {
    StudentEntity.Status st = status == null ? null : StudentEntity.Status.valueOf(status.name());
    Page<StudentEntity> result =
        students.search(
            classId,
            Text.clean(section) == null ? null : Text.clean(section).toUpperCase(),
            st,
            Text.likePattern(q),
            Pages.of(page, size, Sort.by("classId", "section", "rollNo")));
    return new StudentPage()
        .items(result.getContent().stream().map(AcademicMapper::toResponse).toList())
        .page(result.getNumber())
        .size(result.getSize())
        .totalItems(result.getTotalElements())
        .totalPages(result.getTotalPages());
  }

  @Transactional(readOnly = true)
  public StudentResponse get(Long id) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isStudent() && !id.equals(me.studentId())) {
      throw new ForbiddenOperationException("Students can only view their own profile.");
    }
    return AcademicMapper.toResponse(require(id));
  }

  /** Someone who was removed earlier and is added again gets their old record back, history included. */
  @Transactional
  public StudentCreatedResponse create(StudentRequest req) {
    StudentEntity s =
        Optional.ofNullable(Text.lowerEmail(req.getEmail())).flatMap(students::findDeletedByEmail).orElseGet(StudentEntity::new);
    boolean restored = s.isDeleted();
    apply(s, req, s.getId());
    if (restored) {
      s.setDeleted(false);
      if (req.getStatus() == null) s.setStatus(StudentEntity.Status.ACTIVE);
    }
    UserAccountService.CreatedAccount account =
        restored
            ? accounts.restoreAccount(s.getUserId(), s.getName(), req.getPassword())
            : accounts.createAccount(s.getEmail(), s.getName(), UserRole.STUDENT, req.getPassword());
    s.setUserId(account.user().getId());
    students.save(s);
    if (s.getStatus() == StudentEntity.Status.INACTIVE) accounts.setActive(s.getUserId(), false);
    return new StudentCreatedResponse()
        .student(AcademicMapper.toResponse(s))
        .credential(new Credential().userId(s.getUserId()).login(account.user().getEmail()).temporaryPassword(account.generatedPassword()));
  }

  @Transactional
  public StudentResponse update(Long id, StudentRequest req) {
    StudentEntity s = require(id);
    apply(s, req, id);
    accounts.updateProfile(s.getUserId(), s.getEmail(), s.getName());
    accounts.setActive(s.getUserId(), s.getStatus() == StudentEntity.Status.ACTIVE);
    return AcademicMapper.toResponse(s);
  }

  /** Soft delete: past attempts stay in reports; sign-in is disabled. */
  @Transactional
  public void delete(Long id) {
    StudentEntity s = require(id);
    s.setDeleted(true);
    s.setStatus(StudentEntity.Status.INACTIVE);
    accounts.setActive(s.getUserId(), false);
  }

  @Transactional
  public void deleteMany(List<Long> ids) {
    if (ids == null || ids.isEmpty()) return;
    for (StudentEntity s : students.findActiveByIds(ids)) {
      s.setDeleted(true);
      s.setStatus(StudentEntity.Status.INACTIVE);
      accounts.setActive(s.getUserId(), false);
    }
  }

  /**
   * Each row commits on its own, so one bad row (duplicate roll number, unknown class) is reported
   * without losing the rest of the sheet. Rows are matched to existing students by email.
   */
  public StudentImportResponse importRows(List<StudentRequest> rows) {
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    StudentImportResponse out =
        new StudentImportResponse().created(0).updated(0).errors(new ArrayList<>()).credentials(new ArrayList<>());
    for (int i = 0; i < rows.size(); i++) {
      StudentRequest row = rows.get(i);
      int rowNo = i + 1;
      try {
        tx.executeWithoutResult(status -> {
          Optional<StudentEntity> existing =
              Optional.ofNullable(Text.lowerEmail(row.getEmail())).flatMap(students::findActiveByEmail);
          if (existing.isPresent()) {
            update(existing.get().getId(), row);
            out.setUpdated(out.getUpdated() + 1);
          } else {
            StudentCreatedResponse created = create(row);
            out.setCreated(out.getCreated() + 1);
            out.getCredentials().add(created.getCredential());
          }
        });
      } catch (BusinessRuleException | DuplicateValueException | NotFoundException | DataIntegrityViolationException e) {
        String msg = e instanceof DataIntegrityViolationException ? "Conflicts with an existing student." : e.getMessage();
        out.getErrors().add(new ImportRowError().row(rowNo).message(msg));
      }
    }
    return out;
  }

  private void apply(StudentEntity s, StudentRequest req, Long id) {
    String name = Text.clean(req.getName());
    String roll = Text.clean(req.getRollNo());
    String email = Text.lowerEmail(req.getEmail());
    String section = Text.clean(req.getSection());
    if (name == null || roll == null || email == null || section == null) {
      throw new BusinessRuleException("Name, roll no, email and section are required.");
    }
    section = section.toUpperCase();
    ClassLevelEntity cls = classes.findById(req.getClassId()).orElseThrow(() -> Exceptions.notFound("Class", req.getClassId()));
    if (!cls.getSections().contains(section)) {
      throw new BusinessRuleException("Section " + section + " doesn't exist in " + cls.displayName() + ".");
    }
    if (students.rollNoTaken(cls.getId(), section, roll, id)) {
      throw new DuplicateValueException("Roll no " + roll + " is already used in " + cls.displayName() + " " + section + ".");
    }
    s.setName(name);
    s.setRollNo(roll);
    s.setEmail(email);
    s.setClassId(cls.getId());
    s.setSection(section);
    s.setPhone(Text.clean(req.getPhone()));
    s.setGuardian(Text.clean(req.getGuardian()));
    if (req.getStatus() != null) s.setStatus(StudentEntity.Status.valueOf(req.getStatus().name()));
  }

  StudentEntity require(Long id) {
    return students.findActive(id).orElseThrow(() -> Exceptions.notFound("Student", id));
  }
}
