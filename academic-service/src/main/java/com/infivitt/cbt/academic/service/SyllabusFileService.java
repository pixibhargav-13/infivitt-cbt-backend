package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.ChapterEntity;
import com.infivitt.cbt.academic.db.ChapterRepository;
import com.infivitt.cbt.academic.db.SyllabusFileEntity;
import com.infivitt.cbt.academic.db.SyllabusFileRepository;
import com.infivitt.cbt.academic.db.SyllabusFileRepository.Summary;
import com.infivitt.cbt.api.academic.model.SyllabusFileResponse;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.Exceptions;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Syllabus PDFs: admins anywhere, teachers in the subjects they teach. */
@Service
@RequiredArgsConstructor
public class SyllabusFileService {

  /** Keep in step with spring.servlet.multipart.max-file-size. */
  public static final long MAX_BYTES = 20L * 1024 * 1024;

  private static final int MAX_FILES_PER_SUBJECT = 100;
  private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};

  /** A stored document, ready to be sent. */
  public record Download(String fileName, byte[] data) {}

  private final SyllabusFileRepository files;
  private final ChapterRepository chapters;
  private final AcademicLookup academic;

  @Transactional(readOnly = true)
  public List<SyllabusFileResponse> list(Long subjectId) {
    academic.requireActiveSubject(subjectId);
    checkAccess(subjectId);
    List<Summary> found = files.summariesBySubject(subjectId);
    Map<Long, String> chapterNames = chapterNames(found);
    AuthenticatedUser me = CurrentUser.get();
    return found.stream().map(f -> toResponse(f, nameOf(chapterNames, f.chapterId()), me)).toList();
  }

  @Transactional
  public SyllabusFileResponse upload(Long subjectId, String title, Long chapterId, String originalName, byte[] data) {
    academic.requireActiveSubject(subjectId);
    checkAccess(subjectId);
    if (data == null || data.length == 0) throw new BusinessRuleException("The file is empty.");
    if (data.length > MAX_BYTES) throw new BusinessRuleException("The file is larger than 20 MB.");
    if (!isPdf(data)) throw new BusinessRuleException("Only PDF files can be uploaded.");
    if (chapterId != null && !academic.chapterBelongsTo(chapterId, subjectId)) {
      throw new BusinessRuleException("The chapter doesn't belong to this subject.");
    }
    if (files.countBySubject(subjectId) >= MAX_FILES_PER_SUBJECT) {
      throw new BusinessRuleException("This subject already has " + MAX_FILES_PER_SUBJECT + " documents. Remove one first.");
    }
    String fileName = safeFileName(originalName);
    AuthenticatedUser me = CurrentUser.get();
    SyllabusFileEntity f = new SyllabusFileEntity();
    f.setSubjectId(subjectId);
    f.setChapterId(chapterId);
    f.setTitle(Text.truncate(Objects.requireNonNullElse(Text.clean(title), fileName.replaceFirst("(?i)\\.pdf$", "")), 255));
    f.setFileName(fileName);
    f.setSizeBytes(data.length);
    f.setData(data);
    f.setUploadedByUserId(me.userId());
    f.setUploadedByName(me.fullName());
    files.save(f);
    Summary s = files.summary(f.getId()).orElseThrow();
    return toResponse(s, nameOf(chapterNames(List.of(s)), chapterId), me);
  }

  @Transactional(readOnly = true)
  public Download download(Long id) {
    SyllabusFileEntity f = files.findById(id).orElseThrow(() -> Exceptions.notFound("Document", id));
    checkAccess(f.getSubjectId());
    return new Download(f.getFileName(), f.getData());
  }

  @Transactional
  public void delete(Long id) {
    Summary f = files.summary(id).orElseThrow(() -> Exceptions.notFound("Document", id));
    checkAccess(f.subjectId());
    if (!canDelete(f, CurrentUser.get())) {
      throw new ForbiddenOperationException("Only the person who uploaded this document (or an admin) can remove it.");
    }
    files.deleteById(id);
  }

  // ---- internals ----------------------------------------------------------------------------

  private void checkAccess(Long subjectId) {
    AuthenticatedUser me = CurrentUser.get();
    if (me.isAdmin()) return;
    if (me.isTeacher() && academic.teacherSubjectIds(me.teacherId()).contains(subjectId)) return;
    throw new NotFoundException("Subject not found");
  }

  private static boolean canDelete(Summary f, AuthenticatedUser me) {
    return me.isAdmin() || me.userId().equals(f.uploadedByUserId());
  }

  private static boolean isPdf(byte[] data) {
    if (data.length < PDF_MAGIC.length) return false;
    for (int i = 0; i < PDF_MAGIC.length; i++) {
      if (data[i] != PDF_MAGIC[i]) return false;
    }
    return true;
  }

  /** The name is echoed in a download header, so it is reduced to plain characters and a .pdf ending. */
  private static String safeFileName(String original) {
    String name = Objects.requireNonNullElse(original, "syllabus.pdf");
    name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
    name = name.replaceAll("[^A-Za-z0-9 ._()\\-]", "_").trim();
    if (name.isEmpty() || name.equals(".pdf")) name = "syllabus.pdf";
    if (!name.toLowerCase().endsWith(".pdf")) name = name + ".pdf";
    return name.length() > 200 ? name.substring(name.length() - 200) : name;
  }

  private Map<Long, String> chapterNames(List<Summary> found) {
    List<Long> ids = found.stream().map(Summary::chapterId).filter(Objects::nonNull).distinct().toList();
    if (ids.isEmpty()) return Map.of();
    return chapters.findAllById(ids).stream().collect(Collectors.toMap(ChapterEntity::getId, ChapterEntity::getName));
  }

  /** A whole-subject document has no chapter; Map.of() refuses a null key, so ask only when there is one. */
  private static String nameOf(Map<Long, String> names, Long chapterId) {
    return chapterId == null ? null : names.get(chapterId);
  }

  private static SyllabusFileResponse toResponse(Summary f, String chapterName, AuthenticatedUser me) {
    return new SyllabusFileResponse()
        .id(f.id())
        .subjectId(f.subjectId())
        .chapterId(f.chapterId())
        .chapterName(chapterName)
        .title(f.title())
        .fileName(f.fileName())
        .sizeBytes(f.sizeBytes())
        .uploadedByName(f.uploadedByName())
        .canDelete(canDelete(f, me))
        .createdAt(Times.toOffset(f.createdAt()));
  }
}
