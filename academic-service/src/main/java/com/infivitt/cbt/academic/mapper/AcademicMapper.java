package com.infivitt.cbt.academic.mapper;

import com.infivitt.cbt.academic.db.BoardEntity;
import com.infivitt.cbt.academic.db.ChapterEntity;
import com.infivitt.cbt.academic.db.ClassLevelEntity;
import com.infivitt.cbt.academic.db.InstituteEntity;
import com.infivitt.cbt.academic.db.StudentEntity;
import com.infivitt.cbt.academic.db.SubjectEntity;
import com.infivitt.cbt.academic.db.TeacherEntity;
import com.infivitt.cbt.api.academic.model.BoardResponse;
import com.infivitt.cbt.api.academic.model.ChapterDto;
import com.infivitt.cbt.api.academic.model.ClassResponse;
import com.infivitt.cbt.api.academic.model.ClassSectionRef;
import com.infivitt.cbt.api.academic.model.InstituteDto;
import com.infivitt.cbt.api.academic.model.Stream;
import com.infivitt.cbt.api.academic.model.StudentResponse;
import com.infivitt.cbt.api.academic.model.StudentStatus;
import com.infivitt.cbt.api.academic.model.SubjectResponse;
import com.infivitt.cbt.api.academic.model.TeacherResponse;
import com.infivitt.cbt.api.academic.model.TeacherStatus;
import java.util.ArrayList;
import java.util.List;

/** Entity -> contract DTO conversions for the academic module. */
public final class AcademicMapper {

  private AcademicMapper() {}

  public static InstituteDto toDto(InstituteEntity e) {
    return new InstituteDto()
        .name(e.getName())
        .city(e.getCity())
        .code(e.getCode())
        .session(e.getSession())
        .address(e.getAddress())
        .phone(e.getPhone())
        .email(e.getEmail())
        .logoUrl(e.getLogoUrl());
  }

  public static BoardResponse toResponse(BoardEntity b, long classCount, long studentCount) {
    return new BoardResponse()
        .id(b.getId())
        .name(b.getName())
        .code(b.getCode())
        .description(b.getDescription())
        .medium(b.getMedium())
        .color(b.getColor())
        .classCount((int) classCount)
        .studentCount((int) studentCount);
  }

  public static ClassResponse toResponse(ClassLevelEntity c, long studentCount) {
    return new ClassResponse()
        .id(c.getId())
        .boardId(c.getBoard().getId())
        .boardCode(c.getBoard().getCode())
        .name(c.getName())
        .stream(c.getStream() == null ? null : Stream.valueOf(c.getStream().name()))
        .displayName(c.displayName())
        .sections(new ArrayList<>(c.getSections()))
        .semesters(c.getSemesters())
        .studentCount((int) studentCount);
  }

  public static SubjectResponse toResponse(SubjectEntity s, List<Long> teacherIds, long questionCount) {
    return new SubjectResponse()
        .id(s.getId())
        .classId(s.getClassLevel().getId())
        .name(s.getName())
        .code(s.getCode())
        .color(s.getColor())
        .chapters(s.getChapters().stream().map(AcademicMapper::toDto).toList())
        .teacherIds(teacherIds)
        .questionCount((int) questionCount);
  }

  public static ChapterDto toDto(ChapterEntity c) {
    return new ChapterDto().id(c.getId()).name(c.getName()).topics(new ArrayList<>(c.getTopics()));
  }

  public static TeacherResponse toResponse(TeacherEntity t, long questionCount, long testCount) {
    return new TeacherResponse()
        .id(t.getId())
        .userId(t.getUserId())
        .name(t.getName())
        .email(t.getEmail())
        .phone(t.getPhone())
        .empId(t.getEmpId())
        .qualification(t.getQualification())
        .subjectIds(t.getSubjectIds().stream().sorted().toList())
        .classTeacherOf(
            t.getClassTeacherClassId() == null
                ? null
                : new ClassSectionRef().classId(t.getClassTeacherClassId()).section(t.getClassTeacherSection()))
        .status(TeacherStatus.valueOf(t.getStatus().name()))
        .joinedAt(t.getJoinedAt())
        .questionCount((int) questionCount)
        .testCount((int) testCount);
  }

  public static StudentResponse toResponse(StudentEntity s) {
    return new StudentResponse()
        .id(s.getId())
        .userId(s.getUserId())
        .name(s.getName())
        .rollNo(s.getRollNo())
        .classId(s.getClassId())
        .section(s.getSection())
        .email(s.getEmail())
        .phone(s.getPhone())
        .guardian(s.getGuardian())
        .status(StudentStatus.valueOf(s.getStatus().name()));
  }
}
