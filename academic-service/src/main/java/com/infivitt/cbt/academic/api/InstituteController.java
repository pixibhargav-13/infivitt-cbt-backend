package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.InstituteService;
import com.infivitt.cbt.api.academic.InstituteApi;
import com.infivitt.cbt.api.academic.model.InstituteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class InstituteController implements InstituteApi {

  private final InstituteService service;

  @Override
  public ResponseEntity<InstituteDto> getInstitute() {
    return ResponseEntity.ok(service.get());
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<InstituteDto> updateInstitute(InstituteDto body) {
    return ResponseEntity.ok(service.update(body));
  }
}
