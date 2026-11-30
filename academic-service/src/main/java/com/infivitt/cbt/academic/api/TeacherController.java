package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.TeacherService;
import com.infivitt.cbt.api.academic.TeacherApi;
import com.infivitt.cbt.api.academic.model.TeacherCreatedResponse;
import com.infivitt.cbt.api.academic.model.TeacherRequest;
import com.infivitt.cbt.api.academic.model.TeacherResponse;
import com.infivitt.cbt.api.academic.model.TeacherStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TeacherController implements TeacherApi {

  private final TeacherService service;

  /** Everyone signed in may read teachers: students see their class teacher on their profile. */
  @Override
  public ResponseEntity<List<TeacherResponse>> listTeachers(String q, TeacherStatus status, Long subjectId) {
    return ResponseEntity.ok(service.list(q, status, subjectId));
  }

  @Override
  public ResponseEntity<TeacherResponse> getTeacher(Long teacherId) {
    return ResponseEntity.ok(service.get(teacherId));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<TeacherCreatedResponse> createTeacher(TeacherRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<TeacherResponse> updateTeacher(Long teacherId, TeacherRequest body) {
    return ResponseEntity.ok(service.update(teacherId, body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> deleteTeacher(Long teacherId) {
    service.delete(teacherId);
    return ResponseEntity.noContent().build();
  }
}
