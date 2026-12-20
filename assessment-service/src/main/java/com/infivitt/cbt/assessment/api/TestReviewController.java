package com.infivitt.cbt.assessment.api;

import com.infivitt.cbt.api.assessment.TestReviewApi;
import com.infivitt.cbt.api.assessment.model.TestResponse;
import com.infivitt.cbt.api.assessment.model.TestReviewDecision;
import com.infivitt.cbt.assessment.service.TestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** A teacher's test reaches students only through here. */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class TestReviewController implements TestReviewApi {

  private final TestService service;

  @Override
  public ResponseEntity<TestResponse> approveTest(Long testId) {
    return ResponseEntity.ok(service.approve(testId));
  }

  @Override
  public ResponseEntity<TestResponse> rejectTest(Long testId, TestReviewDecision body) {
    return ResponseEntity.ok(service.reject(testId, body.getNote()));
  }
}
