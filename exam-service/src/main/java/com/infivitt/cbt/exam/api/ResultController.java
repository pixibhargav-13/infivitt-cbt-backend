package com.infivitt.cbt.exam.api;

import com.infivitt.cbt.api.exam.ResultApi;
import com.infivitt.cbt.api.exam.model.AttemptResult;
import com.infivitt.cbt.exam.service.ResultService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ResultController implements ResultApi {

  private final ResultService service;

  /** Students: own attempts only; staff: tests they can see. Enforced in the service. */
  @Override
  public ResponseEntity<AttemptResult> getAttemptResult(Long attemptId) {
    return ResponseEntity.ok(service.forAttempt(attemptId));
  }

  @Override
  @PreAuthorize("hasRole('STUDENT')")
  public ResponseEntity<AttemptResult> getMyTestResult(Long testId) {
    return ResponseEntity.ok(service.forMyTest(testId));
  }
}
