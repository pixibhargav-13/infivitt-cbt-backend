package com.infivitt.cbt.exam.domain;

import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.common.util.Numbers;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The marking scheme. A line-for-line port of the frontend's {@code scoring.ts} so the server's
 * score is exactly the score the UI used to compute:
 *
 * <ul>
 *   <li>MCQ / TRUE_FALSE / ASSERTION - right option: full marks; wrong: minus negative.
 *   <li>MSQ - any wrong pick: minus negative; all right picks: full; some right picks only:
 *       proportional partial marks.
 *   <li>FILL_BLANK - any accepted answer, compared ignoring case, spaces and full stops.
 *   <li>NUMERIC - within tolerance.
 *   <li>MATCH - all pairs: full; none: zero (no negative); some: proportional.
 *   <li>SHORT / LONG - teacher's marks; pending until given.
 *   <li>Unanswered - skipped, zero.
 * </ul>
 *
 * Pure and stateless; unit-tested in isolation.
 */
public final class ScoringEngine {

  private ScoringEngine() {}

  public record QResult(Verdict verdict, double marks) {}

  public record SectionScore(
      Long id, String title, Long subjectId, double score, double total, int correct, int wrong, int skipped) {}

  public record Summary(
      double score,
      double total,
      double percent,
      int correct,
      int wrong,
      int partial,
      int skipped,
      int pending,
      List<SectionScore> sections,
      Map<Long, QResult> perQuestion) {}

  public static QResult evaluate(QuestionSnapshot q, Answer a, boolean negativeOn, Double manual) {
    if (q.type().isManual()) {
      if (!Answer.isAnswered(a)) return new QResult(Verdict.SKIPPED, 0);
      if (manual == null) return new QResult(Verdict.PENDING, 0);
      Verdict v = manual >= q.marks() ? Verdict.CORRECT : manual > 0 ? Verdict.PARTIAL : Verdict.WRONG;
      return new QResult(v, manual);
    }
    if (!Answer.isAnswered(a)) return new QResult(Verdict.SKIPPED, 0);
    double neg = negativeOn ? -q.negative() : 0;

    return switch (q.type()) {
      case MCQ, TRUE_FALSE, ASSERTION -> {
        boolean ok = a.selected() != null && !a.selected().isEmpty() && !q.correct().isEmpty()
            && a.selected().getFirst().equals(q.correct().getFirst());
        yield ok ? new QResult(Verdict.CORRECT, q.marks()) : new QResult(Verdict.WRONG, neg);
      }
      case MSQ -> {
        Set<String> picked = new HashSet<>(a.selected() == null ? List.of() : a.selected());
        Set<String> correct = new HashSet<>(q.correct());
        boolean wrongPick = picked.stream().anyMatch(p -> !correct.contains(p));
        if (wrongPick || picked.isEmpty()) yield new QResult(Verdict.WRONG, neg);
        if (picked.size() == correct.size()) yield new QResult(Verdict.CORRECT, q.marks());
        yield new QResult(Verdict.PARTIAL, Numbers.round2(q.marks() * picked.size() / correct.size()));
      }
      case FILL_BLANK -> {
        String given = normalize(a.text() == null ? "" : a.text());
        boolean ok = Arrays.stream((q.answerText() == null ? "" : q.answerText()).split("\\|"))
            .map(ScoringEngine::normalize)
            .filter(s -> !s.isEmpty())
            .anyMatch(given::equals);
        yield ok ? new QResult(Verdict.CORRECT, q.marks()) : new QResult(Verdict.WRONG, neg);
      }
      case NUMERIC -> {
        Double v = parseNumber(a.text());
        boolean ok = v != null && q.numericValue() != null
            && Math.abs(v - q.numericValue()) <= (q.numericTolerance() == null ? 0 : q.numericTolerance()) + 1e-9;
        yield ok ? new QResult(Verdict.CORRECT, q.marks()) : new QResult(Verdict.WRONG, neg);
      }
      case MATCH -> {
        Map<Integer, Integer> map = a.matches() == null ? Map.of() : a.matches();
        int n = q.pairs().size();
        int right = 0;
        for (int i = 0; i < n; i++) if (Integer.valueOf(i).equals(map.get(i))) right++;
        if (n > 0 && right == n) yield new QResult(Verdict.CORRECT, q.marks());
        if (right == 0) yield new QResult(Verdict.WRONG, 0);
        yield new QResult(Verdict.PARTIAL, Numbers.round2(q.marks() * right / n));
      }
      case SHORT, LONG -> new QResult(Verdict.SKIPPED, 0); // handled above
    };
  }

  /**
   * Scores a whole attempt section by section.
   *
   * @param answers canonical answers by question id (missing = not answered)
   * @param manual teacher marks by question id (SHORT / LONG)
   */
  public static Summary summarise(
      TestSnapshot test, Map<Long, QuestionSnapshot> questions, Map<Long, Answer> answers, Map<Long, Double> manual) {
    double score = 0, total = 0;
    int correct = 0, wrong = 0, partial = 0, skipped = 0, pending = 0;
    Map<Long, QResult> perQuestion = new LinkedHashMap<>();
    List<SectionScore> sections = new ArrayList<>();
    boolean negativeOn = test.settings().negativeMarking();

    for (TestSnapshot.Section sec : test.sections()) {
      double ss = 0, st = 0;
      int sc = 0, sw = 0, sk = 0;
      for (Long id : sec.questionIds()) {
        QuestionSnapshot q = questions.get(id);
        if (q == null) continue;
        QResult r = evaluate(q, answers.get(id), negativeOn, manual.get(id));
        perQuestion.put(id, r);
        ss += r.marks();
        st += q.marks();
        switch (r.verdict()) {
          case CORRECT -> { correct++; sc++; }
          case WRONG -> { wrong++; sw++; }
          case PARTIAL -> partial++;
          case PENDING -> pending++;
          case SKIPPED -> { skipped++; sk++; }
        }
      }
      score += ss;
      total += st;
      sections.add(new SectionScore(sec.id(), sec.title(), sec.subjectId(), Numbers.round2(ss), st, sc, sw, sk));
    }
    double percent = total > 0 ? Numbers.round2(Math.max(score, 0) / total * 100) : 0;
    return new Summary(Numbers.round2(score), Numbers.round2(total), percent, correct, wrong, partial, skipped, pending,
        sections, perQuestion);
  }

  /** Lower-case, no whitespace, no full stops - the frontend's norm(). */
  static String normalize(String s) {
    return s.toLowerCase(Locale.ROOT).replaceAll("\\s+", "").replace(".", "");
  }

  /** Like parseFloat: leading number, tolerant of trailing text ("12 cm"). */
  static Double parseNumber(String s) {
    if (s == null) return null;
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*([+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?)").matcher(s);
    if (!m.find()) return null;
    try {
      return Double.parseDouble(m.group(1));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /** Convenience for callers that only know the type. */
  public static boolean isManual(QuestionKind kind) {
    return kind.isManual();
  }
}
