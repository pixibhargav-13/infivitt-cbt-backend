package com.infivitt.cbt.assessment.api;

import com.infivitt.cbt.api.assessment.TestApi;
import com.infivitt.cbt.api.assessment.model.TestRequest;
import com.infivitt.cbt.api.assessment.model.TestResponse;
import com.infivitt.cbt.api.assessment.model.TestReviewStatus;
import com.infivitt.cbt.api.assessment.model.TestStatus;
import com.infivitt.cbt.assessment.service.TestService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Authoring side only; students see tests through the exam API, which hides the answer key. */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class TestController implements TestApi {

  private final TestService service;

  @Override
  public ResponseEntity<List<TestResponse>> listTests(
      Long classId, TestStatus status, Boolean mine, TestReviewStatus review) {
    return ResponseEntity.ok(service.list(classId, status, mine, review));
  }

  @Override
  public ResponseEntity<TestResponse> getTest(Long testId) {
    return ResponseEntity.ok(service.get(testId));
  }

  @Override
  public ResponseEntity<TestResponse> createTest(TestRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  public ResponseEntity<TestResponse> updateTest(Long testId, TestRequest body) {
    return ResponseEntity.ok(service.update(testId, body));
  }

  @Override
  public ResponseEntity<Void> deleteTest(Long testId) {
    service.delete(testId);
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<TestResponse> publishTest(Long testId) {
    return ResponseEntity.ok(service.publish(testId));
  }

  @Override
  public ResponseEntity<TestResponse> unpublishTest(Long testId) {
    return ResponseEntity.ok(service.unpublish(testId));
  }

  @Override
  public ResponseEntity<TestResponse> duplicateTest(Long testId) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.duplicate(testId));
  }
}
