package com.infivitt.cbt.report.api;

import com.infivitt.cbt.api.report.DashboardApi;
import com.infivitt.cbt.api.report.model.AdminDashboard;
import com.infivitt.cbt.api.report.model.ResultsOverview;
import com.infivitt.cbt.api.report.model.TeacherDashboard;
import com.infivitt.cbt.report.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class DashboardController implements DashboardApi {

  private final DashboardService service;

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<AdminDashboard> getAdminDashboard() {
    return ResponseEntity.ok(service.admin());
  }

  @Override
  @PreAuthorize("hasRole('TEACHER')")
  public ResponseEntity<TeacherDashboard> getTeacherDashboard() {
    return ResponseEntity.ok(service.teacher());
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ResultsOverview> getResultsOverview(Long classId) {
    return ResponseEntity.ok(service.overview(classId));
  }
}
