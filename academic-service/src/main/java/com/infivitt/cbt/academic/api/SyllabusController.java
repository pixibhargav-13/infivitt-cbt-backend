package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.SyllabusFileService;
import com.infivitt.cbt.api.academic.SyllabusApi;
import com.infivitt.cbt.api.academic.model.SyllabusFileResponse;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class SyllabusController implements SyllabusApi {

  private final SyllabusFileService service;

  @Override
  public ResponseEntity<List<SyllabusFileResponse>> listSyllabusFiles(Long subjectId) {
    return ResponseEntity.ok(service.list(subjectId));
  }

  @Override
  public ResponseEntity<SyllabusFileResponse> uploadSyllabusFile(
      Long subjectId, MultipartFile file, String title, Long chapterId) {
    byte[] data;
    try {
      data = file.getBytes();
    } catch (IOException e) {
      throw new BusinessRuleException("The file could not be read. Try uploading it again.");
    }
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(service.upload(subjectId, title, chapterId, file.getOriginalFilename(), data));
  }

  @Override
  public ResponseEntity<Resource> downloadSyllabusFile(Long fileId) {
    SyllabusFileService.Download d = service.download(fileId);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .contentLength(d.data().length)
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(d.fileName()).build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .body(new ByteArrayResource(d.data()));
  }

  @Override
  public ResponseEntity<Void> deleteSyllabusFile(Long fileId) {
    service.delete(fileId);
    return ResponseEntity.noContent().build();
  }
}
