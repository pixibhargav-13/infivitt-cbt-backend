package com.infivitt.cbt.exam.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.questionbank.domain.OptionItem;
import com.infivitt.cbt.questionbank.domain.PairItem;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Expected values mirror the frontend's scoring.ts for the same inputs. */
class ScoringEngineTest {

  private static final List<OptionItem> ABCD =
      List.of(new OptionItem("a", "A"), new OptionItem("b", "B"), new OptionItem("c", "C"), new OptionItem("d", "D"));

  private static QuestionSnapshot q(long id, QuestionKind type, List<String> correct, double marks, double negative) {
    return new QuestionSnapshot(id, 1L, 1L, null, type, "t", null, ABCD, correct, null, null, null, List.of(), null,
        "Easy", marks, negative, false);
  }

  @Test
  void mcqRightWrongAndSkipped() {
    QuestionSnapshot mcq = q(1, QuestionKind.MCQ, List.of("b"), 1, 0.25);
    assertThat(ScoringEngine.evaluate(mcq, Answer.ofSelected(List.of("b")), true, null))
        .isEqualTo(new ScoringEngine.QResult(Verdict.CORRECT, 1));
    assertThat(ScoringEngine.evaluate(mcq, Answer.ofSelected(List.of("a")), true, null))
        .isEqualTo(new ScoringEngine.QResult(Verdict.WRONG, -0.25));
    assertThat(ScoringEngine.evaluate(mcq, Answer.ofSelected(List.of("a")), false, null).marks()).isEqualTo(-0.0);
    assertThat(ScoringEngine.evaluate(mcq, null, true, null).verdict()).isEqualTo(Verdict.SKIPPED);
    assertThat(ScoringEngine.evaluate(mcq, Answer.ofSelected(List.of()), true, null).verdict()).isEqualTo(Verdict.SKIPPED);
  }

  @Test
  void msqPartialAndWrongPick() {
    QuestionSnapshot msq = q(2, QuestionKind.MSQ, List.of("a", "c", "d"), 2, 0.5);
    assertThat(ScoringEngine.evaluate(msq, Answer.ofSelected(List.of("a", "c", "d")), true, null).verdict()).isEqualTo(Verdict.CORRECT);
    ScoringEngine.QResult partial = ScoringEngine.evaluate(msq, Answer.ofSelected(List.of("a")), true, null);
    assertThat(partial.verdict()).isEqualTo(Verdict.PARTIAL);
    assertThat(partial.marks()).isEqualTo(0.67);
    assertThat(ScoringEngine.evaluate(msq, Answer.ofSelected(List.of("a", "b")), true, null))
        .isEqualTo(new ScoringEngine.QResult(Verdict.WRONG, -0.5));
  }

  @Test
  void fillBlankNormalisesCaseSpacesAndStops() {
    QuestionSnapshot fb = new QuestionSnapshot(3L, 1L, 1L, null, QuestionKind.FILL_BLANK, "t", null, List.of(), List.of(),
        "Quadratic|second degree", null, null, List.of(), null, "Easy", 1, 0, false);
    assertThat(ScoringEngine.evaluate(fb, Answer.ofText("  QUAD ratic. "), true, null).verdict()).isEqualTo(Verdict.CORRECT);
    assertThat(ScoringEngine.evaluate(fb, Answer.ofText("Second Degree"), true, null).verdict()).isEqualTo(Verdict.CORRECT);
    assertThat(ScoringEngine.evaluate(fb, Answer.ofText("cubic"), true, null).verdict()).isEqualTo(Verdict.WRONG);
  }

  @Test
  void numericWithinTolerance() {
    QuestionSnapshot num = new QuestionSnapshot(4L, 1L, 1L, null, QuestionKind.NUMERIC, "t", null, List.of(), List.of(),
        null, 9.8, 0.1, List.of(), null, "Easy", 2, 0.5, false);
    assertThat(ScoringEngine.evaluate(num, Answer.ofText("9.75"), true, null).verdict()).isEqualTo(Verdict.CORRECT);
    assertThat(ScoringEngine.evaluate(num, Answer.ofText("9.9 m/s2"), true, null).verdict()).isEqualTo(Verdict.CORRECT);
    assertThat(ScoringEngine.evaluate(num, Answer.ofText("10"), true, null).marks()).isEqualTo(-0.5);
    assertThat(ScoringEngine.evaluate(num, Answer.ofText("abc"), true, null).verdict()).isEqualTo(Verdict.WRONG);
  }

  @Test
  void matchIsProportionalAndNeverNegative() {
    List<PairItem> pairs = List.of(new PairItem("1", "a"), new PairItem("2", "b"), new PairItem("3", "c"), new PairItem("4", "d"));
    QuestionSnapshot m = new QuestionSnapshot(5L, 1L, 1L, null, QuestionKind.MATCH, "t", null, List.of(), List.of(),
        null, null, null, pairs, null, "Easy", 4, 1, false);
    assertThat(ScoringEngine.evaluate(m, Answer.ofMatches(Map.of(0, 0, 1, 1, 2, 2, 3, 3)), true, null).verdict()).isEqualTo(Verdict.CORRECT);
    assertThat(ScoringEngine.evaluate(m, Answer.ofMatches(Map.of(0, 0, 1, 1, 2, 3, 3, 2)), true, null))
        .isEqualTo(new ScoringEngine.QResult(Verdict.PARTIAL, 2));
    assertThat(ScoringEngine.evaluate(m, Answer.ofMatches(Map.of(0, 1, 1, 0)), true, null))
        .isEqualTo(new ScoringEngine.QResult(Verdict.WRONG, 0));
  }

  @Test
  void manualAnswersArePendingUntilMarked() {
    QuestionSnapshot shortQ = q(6, QuestionKind.SHORT, List.of(), 3, 0);
    assertThat(ScoringEngine.evaluate(shortQ, Answer.ofText("text"), true, null).verdict()).isEqualTo(Verdict.PENDING);
    assertThat(ScoringEngine.evaluate(shortQ, Answer.ofText("text"), true, 1.5))
        .isEqualTo(new ScoringEngine.QResult(Verdict.PARTIAL, 1.5));
    assertThat(ScoringEngine.evaluate(shortQ, Answer.ofText("text"), true, 3.0).verdict()).isEqualTo(Verdict.CORRECT);
    assertThat(ScoringEngine.evaluate(shortQ, Answer.ofText(" "), true, null).verdict()).isEqualTo(Verdict.SKIPPED);
  }

  @Test
  void summaryNeverShowsNegativePercent() {
    QuestionSnapshot mcq = q(1, QuestionKind.MCQ, List.of("b"), 1, 1);
    TestSnapshot test = new TestSnapshot(1L, "T", "Class Test", 1L, 1, 30, Instant.EPOCH, Instant.EPOCH.plusSeconds(3600),
        null, new TestSnapshot.Settings(false, false, true, true, true, true, 3, false), true, List.of("A"),
        List.of(new TestSnapshot.Section(10L, "S", 1L, List.of(1L))), null);
    ScoringEngine.Summary s = ScoringEngine.summarise(test, Map.of(1L, mcq), Map.of(1L, Answer.ofSelected(List.of("a"))), Map.of());
    assertThat(s.score()).isEqualTo(-1);
    assertThat(s.percent()).isEqualTo(0);
    assertThat(s.sections().getFirst().wrong()).isEqualTo(1);
  }

  @Test
  void gradesFollowNinePointScale() {
    assertThat(Grades.of(91).grade()).isEqualTo("A1");
    assertThat(Grades.of(90.99).grade()).isEqualTo("A2");
    assertThat(Grades.of(33).grade()).isEqualTo("D");
    assertThat(Grades.of(32.99).grade()).isEqualTo("E");
  }
}
