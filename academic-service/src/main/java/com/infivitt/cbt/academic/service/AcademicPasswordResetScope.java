package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.StudentRepository;
import com.infivitt.cbt.academic.db.SubjectEntity;
import com.infivitt.cbt.academic.db.SubjectRepository;
import com.infivitt.cbt.academic.db.TeacherEntity;
import com.infivitt.cbt.academic.db.TeacherRepository;
import com.infivitt.cbt.usermanagement.service.PasswordResetScope;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** A teacher answers forgot-password requests from students of the classes they teach or are class teacher of. */
@Component
@RequiredArgsConstructor
public class AcademicPasswordResetScope implements PasswordResetScope {

  private final TeacherRepository teachers;
  private final SubjectRepository subjects;
  private final StudentRepository students;

  @Override
  @Transactional(readOnly = true)
  public Set<Long> studentUserIdsForTeacher(Long teacherId) {
    TeacherEntity teacher = teachers.findActive(teacherId).orElse(null);
    if (teacher == null) return Set.of();
    Set<Long> classIds = new HashSet<>();
    if (!teacher.getSubjectIds().isEmpty()) {
      for (SubjectEntity s : subjects.findActiveByIds(teacher.getSubjectIds())) classIds.add(s.getClassLevel().getId());
    }
    if (teacher.getClassTeacherClassId() != null) classIds.add(teacher.getClassTeacherClassId());
    return classIds.isEmpty() ? Set.of() : new HashSet<>(students.findUserIdsByClassIds(classIds));
  }
}
