package com.infivitt.cbt.exam.api;

import com.infivitt.cbt.api.exam.AttemptRecordApi;
import com.infivitt.cbt.api.exam.model.AttemptRecord;
import com.infivitt.cbt.exam.service.AttemptRecordService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class AttemptRecordController implements AttemptRecordApi {

  private final AttemptRecordService service;

  @Override
  public ResponseEntity<List<AttemptRecord>> listAttemptRecords(Long testId) {
    return ResponseEntity.ok(service.list(testId));
  }
}
