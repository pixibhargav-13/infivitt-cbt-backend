package com.infivitt.cbt.report.api;

import com.infivitt.cbt.api.report.ReportApi;
import com.infivitt.cbt.api.report.model.TestReport;
import com.infivitt.cbt.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class ReportController implements ReportApi {

  private final ReportService service;

  @Override
  public ResponseEntity<TestReport> getTestReport(Long testId) {
    return ResponseEntity.ok(service.report(testId));
  }

  @Override
  public ResponseEntity<String> exportTestReport(Long testId) {
    return ResponseEntity.ok()
        .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"test-" + testId + "-results.csv\"")
        .body(service.exportCsv(testId));
  }
}
