package com.infivitt.cbt.exam.api;

import com.infivitt.cbt.api.exam.StudentExamApi;
import com.infivitt.cbt.api.exam.model.ExamSession;
import com.infivitt.cbt.api.exam.model.ProctorEventRequest;
import com.infivitt.cbt.api.exam.model.ProctorEventResponse;
import com.infivitt.cbt.api.exam.model.SaveAnswersRequest;
import com.infivitt.cbt.api.exam.model.SaveAnswersResponse;
import com.infivitt.cbt.api.exam.model.StudentTestCard;
import com.infivitt.cbt.api.exam.model.SubmitAttemptRequest;
import com.infivitt.cbt.api.exam.model.SubmitAttemptResponse;
import com.infivitt.cbt.exam.service.ExamService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('STUDENT')")
public class StudentExamController implements StudentExamApi {

  private final ExamService service;
  private final HttpServletRequest request;

  @Override
  public ResponseEntity<List<StudentTestCard>> listMyTests() {
    return ResponseEntity.ok(service.listMyTests());
  }

  @Override
  public ResponseEntity<StudentTestCard> getMyTest(Long testId) {
    return ResponseEntity.ok(service.getMyTest(testId));
  }

  @Override
  public ResponseEntity<ExamSession> startAttempt(Long testId) {
    return ResponseEntity.ok(service.start(testId, request.getRemoteAddr(), request.getHeader("User-Agent")));
  }

  @Override
  public ResponseEntity<ExamSession> getSession(Long attemptId) {
    return ResponseEntity.ok(service.getSession(attemptId));
  }

  @Override
  public ResponseEntity<SaveAnswersResponse> saveAnswers(Long attemptId, SaveAnswersRequest body) {
    return ResponseEntity.ok(service.save(attemptId, body.getItems()));
  }

  @Override
  public ResponseEntity<ProctorEventResponse> reportProctorEvent(Long attemptId, ProctorEventRequest body) {
    return ResponseEntity.ok(service.proctorEvent(attemptId, body.getType()));
  }

  @Override
  public ResponseEntity<SubmitAttemptResponse> submitAttempt(Long attemptId, SubmitAttemptRequest body) {
    return ResponseEntity.ok(service.submit(attemptId, body == null ? null : body.getReason(), body == null ? null : body.getItems()));
  }
}
