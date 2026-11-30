package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.StudentService;
import com.infivitt.cbt.api.academic.StudentApi;
import com.infivitt.cbt.api.academic.model.IdListRequest;
import com.infivitt.cbt.api.academic.model.StudentCreatedResponse;
import com.infivitt.cbt.api.academic.model.StudentImportRequest;
import com.infivitt.cbt.api.academic.model.StudentImportResponse;
import com.infivitt.cbt.api.academic.model.StudentPage;
import com.infivitt.cbt.api.academic.model.StudentRequest;
import com.infivitt.cbt.api.academic.model.StudentResponse;
import com.infivitt.cbt.api.academic.model.StudentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StudentController implements StudentApi {

  private final StudentService service;

  @Override
  @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
  public ResponseEntity<StudentPage> listStudents(
      Long classId, String section, StudentStatus status, String q, Integer page, Integer size) {
    return ResponseEntity.ok(service.list(classId, section, status, q, page, size));
  }

  /** Admins and teachers see anyone; a student only themself (checked in the service). */
  @Override
  public ResponseEntity<StudentResponse> getStudent(Long studentId) {
    return ResponseEntity.ok(service.get(studentId));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<StudentCreatedResponse> createStudent(StudentRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<StudentResponse> updateStudent(Long studentId, StudentRequest body) {
    return ResponseEntity.ok(service.update(studentId, body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> deleteStudent(Long studentId) {
    service.delete(studentId);
    return ResponseEntity.noContent().build();
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> deleteStudents(IdListRequest body) {
    service.deleteMany(body.getIds());
    return ResponseEntity.noContent().build();
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<StudentImportResponse> importStudents(StudentImportRequest body) {
    return ResponseEntity.ok(service.importRows(body.getRows()));
  }
}
