package com.infivitt.cbt.questionbank.api;

import com.infivitt.cbt.api.questionbank.QuestionReviewApi;
import com.infivitt.cbt.api.questionbank.model.QuestionIdList;
import com.infivitt.cbt.api.questionbank.model.QuestionResponse;
import com.infivitt.cbt.api.questionbank.model.QuestionReviewDecision;
import com.infivitt.cbt.questionbank.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Only an admin decides what enters the approved bank. */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class QuestionReviewController implements QuestionReviewApi {

  private final QuestionService service;

  @Override
  public ResponseEntity<Void> approveQuestions(QuestionIdList body) {
    service.approve(body.getIds());
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<QuestionResponse> rejectQuestion(Long questionId, QuestionReviewDecision body) {
    return ResponseEntity.ok(service.reject(questionId, body.getNote()));
  }
}
