package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.StudentRepository;
import com.infivitt.cbt.academic.db.TeacherRepository;
import com.infivitt.cbt.usermanagement.service.ProfileLinkResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AcademicProfileLinkResolver implements ProfileLinkResolver {

  private final TeacherRepository teachers;
  private final StudentRepository students;

  @Override
  public Long teacherIdForUser(Long userId) {
    return teachers.findIdByUserId(userId).orElse(null);
  }

  @Override
  public Long studentIdForUser(Long userId) {
    return students.findIdByUserId(userId).orElse(null);
  }
}
