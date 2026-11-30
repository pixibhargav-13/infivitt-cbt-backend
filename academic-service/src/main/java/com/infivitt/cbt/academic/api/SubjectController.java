package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.SubjectService;
import com.infivitt.cbt.api.academic.SubjectApi;
import com.infivitt.cbt.api.academic.model.IdListRequest;
import com.infivitt.cbt.api.academic.model.SubjectRequest;
import com.infivitt.cbt.api.academic.model.SubjectResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SubjectController implements SubjectApi {

  private final SubjectService service;

  @Override
  public ResponseEntity<List<SubjectResponse>> listSubjects(Long classId, Boolean mine) {
    return ResponseEntity.ok(service.list(classId, mine));
  }

  @Override
  public ResponseEntity<SubjectResponse> getSubject(Long subjectId) {
    return ResponseEntity.ok(service.get(subjectId));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<SubjectResponse> createSubject(SubjectRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<SubjectResponse> updateSubject(Long subjectId, SubjectRequest body) {
    return ResponseEntity.ok(service.update(subjectId, body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> deleteSubject(Long subjectId) {
    service.delete(subjectId);
    return ResponseEntity.noContent().build();
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<SubjectResponse> assignSubjectTeachers(Long subjectId, IdListRequest body) {
    return ResponseEntity.ok(service.assignTeachers(subjectId, body.getIds()));
  }
}
