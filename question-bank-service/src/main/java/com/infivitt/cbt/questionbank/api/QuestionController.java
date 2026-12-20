package com.infivitt.cbt.questionbank.api;

import com.infivitt.cbt.api.questionbank.QuestionApi;
import com.infivitt.cbt.api.questionbank.model.Difficulty;
import com.infivitt.cbt.api.questionbank.model.QuestionPage;
import com.infivitt.cbt.api.questionbank.model.QuestionRequest;
import com.infivitt.cbt.api.questionbank.model.QuestionResponse;
import com.infivitt.cbt.api.questionbank.model.QuestionReviewStatus;
import com.infivitt.cbt.api.questionbank.model.QuestionType;
import com.infivitt.cbt.questionbank.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Students never reach the bank: it holds the answer keys. */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class QuestionController implements QuestionApi {

  private final QuestionService service;

  @Override
  public ResponseEntity<QuestionPage> listQuestions(
      Long subjectId, Long chapterId, QuestionType type, Difficulty difficulty, Long createdBy,
      QuestionReviewStatus review, String q, Integer page, Integer size) {
    return ResponseEntity.ok(service.list(subjectId, chapterId, type, difficulty, createdBy, review, q, page, size));
  }

  @Override
  public ResponseEntity<QuestionResponse> getQuestion(Long questionId) {
    return ResponseEntity.ok(service.get(questionId));
  }

  @Override
  public ResponseEntity<QuestionResponse> createQuestion(QuestionRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  public ResponseEntity<QuestionResponse> updateQuestion(Long questionId, QuestionRequest body) {
    return ResponseEntity.ok(service.update(questionId, body));
  }

  @Override
  public ResponseEntity<Void> deleteQuestion(Long questionId) {
    service.delete(questionId);
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<QuestionResponse> duplicateQuestion(Long questionId) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.duplicate(questionId));
  }
}
