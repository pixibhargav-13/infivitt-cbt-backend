package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.ChapterEntity;
import com.infivitt.cbt.academic.db.ChapterRepository;
import com.infivitt.cbt.academic.db.ClassLevelEntity;
import com.infivitt.cbt.academic.db.ClassLevelRepository;
import com.infivitt.cbt.academic.db.StudentEntity;
import com.infivitt.cbt.academic.db.StudentRepository;
import com.infivitt.cbt.academic.db.SubjectEntity;
import com.infivitt.cbt.academic.db.SubjectRepository;
import com.infivitt.cbt.academic.db.TeacherEntity;
import com.infivitt.cbt.academic.db.TeacherRepository;
import com.infivitt.cbt.common.exception.Exceptions;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only view of the academic structure for the modules built on top of it (question bank,
 * assessment, exam, reports). Returns small immutable records rather than entities so other modules
 * never hold managed academic entities.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AcademicLookup {

  public record SubjectInfo(Long id, Long classId, String name, String code, String color, boolean deleted) {}

  public record ChapterInfo(Long id, Long subjectId, String name) {}

  public record ClassInfo(Long id, Long boardId, String name, String displayName, List<String> sections, int semesters) {}

  public record TeacherInfo(Long id, Long userId, String name, Set<Long> subjectIds, boolean deleted) {}

  public record StudentInfo(
      Long id, Long userId, String name, String rollNo, Long classId, String section, boolean active, boolean deleted) {}

  private final SubjectRepository subjects;
  private final ChapterRepository chapters;
  private final ClassLevelRepository classes;
  private final TeacherRepository teachers;
  private final StudentRepository students;

  // ---- subjects & chapters ------------------------------------------------------------------

  public SubjectInfo requireActiveSubject(Long id) {
    return subjects.findActive(id).map(AcademicLookup::subject).orElseThrow(() -> Exceptions.notFound("Subject", id));
  }

  /** Subjects by id, including removed ones (old tests and results still name them). */
  public Map<Long, SubjectInfo> subjects(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return Map.of();
    return subjects.findAnyByIds(ids).stream().collect(Collectors.toMap(SubjectEntity::getId, AcademicLookup::subject));
  }

  public List<SubjectInfo> activeSubjects() {
    return subjects.findActiveByClass(null).stream().map(AcademicLookup::subject).toList();
  }

  public Map<Long, ChapterInfo> chapters(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return Map.of();
    return chapters.findByIds(ids).stream()
        .collect(Collectors.toMap(ChapterEntity::getId, c -> new ChapterInfo(c.getId(), c.getSubject().getId(), c.getName())));
  }

  public boolean chapterBelongsTo(Long chapterId, Long subjectId) {
    return chapters.findById(chapterId).map(c -> c.getSubject().getId().equals(subjectId)).orElse(false);
  }

  // ---- classes ------------------------------------------------------------------------------

  public ClassInfo requireClass(Long id) {
    return classes.findById(id).map(AcademicLookup::cls).orElseThrow(() -> Exceptions.notFound("Class", id));
  }

  public Map<Long, ClassInfo> classes(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return Map.of();
    return classes.findAllById(ids).stream().collect(Collectors.toMap(ClassLevelEntity::getId, AcademicLookup::cls));
  }

  public List<ClassInfo> allClasses() {
    return classes.findAllWithBoard().stream().map(AcademicLookup::cls).toList();
  }

  // ---- teachers -----------------------------------------------------------------------------

  public TeacherInfo requireTeacher(Long id) {
    return teachers.findById(id).map(AcademicLookup::teacher).orElseThrow(() -> Exceptions.notFound("Teacher", id));
  }

  public Set<Long> teacherSubjectIds(Long teacherId) {
    return teachers.findActive(teacherId).map(t -> Set.copyOf(t.getSubjectIds())).orElse(Set.of());
  }

  public Map<Long, String> teacherNames(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return Map.of();
    return teachers.findAnyByIds(ids).stream().collect(Collectors.toMap(TeacherEntity::getId, TeacherEntity::getName));
  }

  public long activeTeacherCount() {
    return teachers.countActive();
  }

  // ---- students -----------------------------------------------------------------------------

  public StudentInfo requireStudent(Long id) {
    return students.findById(id).map(AcademicLookup::student).orElseThrow(() -> Exceptions.notFound("Student", id));
  }

  /** Students by id, including removed ones. */
  public Map<Long, StudentInfo> students(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return Map.of();
    Map<Long, StudentInfo> out = new HashMap<>();
    for (StudentEntity s : students.findAnyByIds(ids)) out.put(s.getId(), student(s));
    return out;
  }

  /** Active, enrolled students who may sit a test for these class sections. */
  public long eligibleCount(Long classId, Collection<String> sections) {
    if (sections == null || sections.isEmpty()) return 0;
    return students.countActiveInSections(classId, sections);
  }

  public Map<Long, Long> studentCountPerClass() {
    return toCountMap(students.countPerClass());
  }

  public long studentCount() {
    return students.countAllActive();
  }

  public long enabledStudentCount() {
    return students.countEnabled();
  }

  public long subjectCount() {
    return subjects.countActive();
  }

  static Map<Long, Long> toCountMap(List<Object[]> rows) {
    return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> ((Number) r[1]).longValue()));
  }

  static <T> Map<Long, T> byId(List<T> list, Function<T, Long> id) {
    return list.stream().collect(Collectors.toMap(id, Function.identity()));
  }

  private static SubjectInfo subject(SubjectEntity s) {
    return new SubjectInfo(s.getId(), s.getClassLevel().getId(), s.getName(), s.getCode(), s.getColor(), s.isDeleted());
  }

  private static ClassInfo cls(ClassLevelEntity c) {
    return new ClassInfo(
        c.getId(), c.getBoard().getId(), c.getName(), c.displayName(), List.copyOf(c.getSections()), c.getSemesters());
  }

  private static TeacherInfo teacher(TeacherEntity t) {
    return new TeacherInfo(t.getId(), t.getUserId(), t.getName(), Set.copyOf(t.getSubjectIds()), t.isDeleted());
  }

  private static StudentInfo student(StudentEntity s) {
    return new StudentInfo(
        s.getId(), s.getUserId(), s.getName(), s.getRollNo(), s.getClassId(), s.getSection(),
        s.getStatus() == StudentEntity.Status.ACTIVE && !s.isDeleted(), s.isDeleted());
  }
}
