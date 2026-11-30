package com.infivitt.cbt.report.api;

import com.infivitt.cbt.api.report.AnalyticsApi;
import com.infivitt.cbt.api.report.model.StudentAnalytics;
import com.infivitt.cbt.report.service.AnalyticsService;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AnalyticsController implements AnalyticsApi {

  private final AnalyticsService service;

  /** Staff: any student; a student: only themself (checked in the service). */
  @Override
  public ResponseEntity<StudentAnalytics> getStudentAnalytics(Long studentId) {
    return ResponseEntity.ok(service.forStudent(studentId));
  }

  @Override
  @PreAuthorize("hasRole('STUDENT')")
  public ResponseEntity<StudentAnalytics> getMyAnalytics() {
    return ResponseEntity.ok(service.forStudent(CurrentUser.requireStudentId()));
  }
}
