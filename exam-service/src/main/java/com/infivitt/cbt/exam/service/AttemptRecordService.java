package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.api.exam.model.AttemptAnswerRecord;
import com.infivitt.cbt.api.exam.model.AttemptRecord;
import com.infivitt.cbt.api.exam.model.QStatus;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.assessment.service.TestLookup;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.exam.db.AttemptAnswerEntity;
import com.infivitt.cbt.exam.db.AttemptEntity;
import com.infivitt.cbt.exam.db.AttemptRepository;
import com.infivitt.cbt.exam.db.AttemptAnswerRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Raw attempts for the staff screens, which compute their own report views from them. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttemptRecordService {

  private final AttemptRepository attempts;
  private final AttemptAnswerRepository answers;
  private final TestLookup tests;
  private final ExamAccess access;

  public List<AttemptRecord> list(Long testId) {
    List<TestSnapshot> visible = (testId == null ? tests.all(null) : List.of(tests.require(testId))).stream()
        .filter(access::staffCanView)
        .toList();
    if (visible.isEmpty()) return List.of();
    List<AttemptEntity> list = attempts.findByTestIds(visible.stream().map(TestSnapshot::id).toList());
    if (list.isEmpty()) return List.of();
    Map<Long, List<AttemptAnswerEntity>> byAttempt = answers.findByAttemptIds(list.stream().map(AttemptEntity::getId).toList())
        .stream().collect(Collectors.groupingBy(AttemptAnswerEntity::getAttemptId));
    return list.stream()
        .map(a -> new AttemptRecord()
            .id(a.getId())
            .testId(a.getTestId())
            .studentId(a.getStudentId())
            .startedAt(Times.toOffset(a.getStartedAt()))
            .submittedAt(Times.toOffset(a.getSubmittedAt()))
            .submitReason(a.getSubmitReason())
            .tabSwitches(a.getTabSwitches())
            .answers(byAttempt.getOrDefault(a.getId(), List.of()).stream()
                .map(r -> new AttemptAnswerRecord()
                    .questionId(r.getQuestionId())
                    .answer(PaperView.toCanonicalPayload(r.answerValue()))
                    .status(QStatus.fromValue(r.getStatus().wire()))
                    .timeSpentSec(r.getTimeSpentSec())
                    .manualMarks(r.getManualMarks())
                    .remark(r.getEvaluatorRemark()))
                .toList()))
        .toList();
  }
}
