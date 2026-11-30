package com.infivitt.cbt.exam.api;

import com.infivitt.cbt.api.exam.EvaluationApi;
import com.infivitt.cbt.api.exam.model.AwardMarksRequest;
import com.infivitt.cbt.api.exam.model.EvaluationItem;
import com.infivitt.cbt.exam.service.EvaluationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class EvaluationController implements EvaluationApi {

  private final EvaluationService service;

  @Override
  public ResponseEntity<List<EvaluationItem>> getEvaluationQueue(Long testId, Boolean includeEvaluated) {
    return ResponseEntity.ok(service.queue(testId, Boolean.TRUE.equals(includeEvaluated)));
  }

  @Override
  public ResponseEntity<EvaluationItem> awardMarks(Long attemptId, Long questionId, AwardMarksRequest body) {
    return ResponseEntity.ok(service.award(attemptId, questionId, body.getMarks(), body.getRemark()));
  }
}
