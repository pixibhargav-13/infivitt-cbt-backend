package com.infivitt.cbt.questionbank.api;

import com.infivitt.cbt.api.questionbank.QuestionImportApi;
import com.infivitt.cbt.api.questionbank.model.QuestionIdList;
import com.infivitt.cbt.api.questionbank.model.QuestionImportRequest;
import com.infivitt.cbt.api.questionbank.model.QuestionImportResponse;
import com.infivitt.cbt.questionbank.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class QuestionImportController implements QuestionImportApi {

  private final QuestionService service;

  @Override
  public ResponseEntity<QuestionImportResponse> importQuestions(QuestionImportRequest body) {
    return ResponseEntity.ok(service.importAll(body.getQuestions()));
  }

  @Override
  public ResponseEntity<Void> deleteQuestions(QuestionIdList body) {
    service.deleteMany(body.getIds());
    return ResponseEntity.noContent().build();
  }
}
