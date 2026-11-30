package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.ClassService;
import com.infivitt.cbt.api.academic.ClassApi;
import com.infivitt.cbt.api.academic.model.ClassRequest;
import com.infivitt.cbt.api.academic.model.ClassResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ClassController implements ClassApi {

  private final ClassService service;

  @Override
  public ResponseEntity<List<ClassResponse>> listClasses(Long boardId) {
    return ResponseEntity.ok(service.list(boardId));
  }

  @Override
  public ResponseEntity<ClassResponse> getClassLevel(Long classId) {
    return ResponseEntity.ok(service.get(classId));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ClassResponse> createClass(ClassRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ClassResponse> updateClass(Long classId, ClassRequest body) {
    return ResponseEntity.ok(service.update(classId, body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> deleteClass(Long classId) {
    service.delete(classId);
    return ResponseEntity.noContent().build();
  }
}
