package com.infivitt.cbt.exam.service;

import com.infivitt.cbt.api.exam.model.AnswerPayload;
import com.infivitt.cbt.api.exam.model.PaperOption;
import com.infivitt.cbt.api.exam.model.PaperQuestion;
import com.infivitt.cbt.api.exam.model.PaperSection;
import com.infivitt.cbt.api.exam.model.QuestionType;
import com.infivitt.cbt.assessment.domain.TestSnapshot;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.exam.domain.Answer;
import com.infivitt.cbt.exam.domain.PaperShuffler;
import com.infivitt.cbt.questionbank.domain.OptionItem;
import com.infivitt.cbt.questionbank.domain.PairItem;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the student's question paper and translates answers between what the student sees and
 * what is stored. The paper carries no answer key: no correct options, accepted answers, numeric
 * values, explanations or match key - and MATCH's right column is always shuffled, because in key
 * order it would be the answer.
 */
public final class PaperView {

  private static final int MAX_TEXT = 20_000;

  private PaperView() {}

  /** Sections and questions in the order this attempt sees them. */
  public static List<PaperSection> build(
      long attemptId, TestSnapshot test, Map<Long, QuestionSnapshot> questions, Map<Long, String> subjectNames) {
    List<PaperSection> out = new ArrayList<>();
    int number = 1;
    for (TestSnapshot.Section sec : test.sections()) {
      List<Long> order = test.settings().shuffleQuestions()
          ? PaperShuffler.shuffle(attemptId, PaperShuffler.sectionKey(sec.id()), sec.questionIds())
          : sec.questionIds();
      List<PaperQuestion> qs = new ArrayList<>();
      for (Long qid : order) {
        QuestionSnapshot q = questions.get(qid);
        if (q == null) continue;
        qs.add(question(attemptId, q, number++, test.settings().shuffleOptions(), test.settings().negativeMarking()));
      }
      out.add(new PaperSection()
          .id(sec.id())
          .title(sec.title())
          .subjectId(sec.subjectId())
          .subjectName(subjectNames.get(sec.subjectId()))
          .questions(qs));
    }
    return out;
  }

  private static PaperQuestion question(long attemptId, QuestionSnapshot q, int number, boolean shuffleOptions, boolean negativeOn) {
    PaperQuestion p = new PaperQuestion()
        .id(q.id())
        .number(number)
        .type(QuestionType.valueOf(q.type().name()))
        .text(q.text())
        .reason(q.reason())
        .marks(q.marks())
        .negative(negativeOn ? q.negative() : 0.0);
    if (q.type().usesOptions()) {
      // Same rule as the frontend: only MCQ and MSQ options are shuffled; True/False and
      // assertion-reason options keep their conventional order.
      List<OptionItem> opts = shuffleOptions && (q.type() == QuestionKind.MCQ || q.type() == QuestionKind.MSQ)
          ? PaperShuffler.shuffle(attemptId, PaperShuffler.optionKey(q.id()), q.options())
          : q.options();
      p.options(opts.stream().map(o -> new PaperOption().id(o.id()).text(o.text())).toList());
    }
    if (q.type() == QuestionKind.MATCH) {
      List<PairItem> pairs = q.pairs();
      int[] perm = PaperShuffler.permutation(attemptId, PaperShuffler.matchKey(q.id()), pairs.size());
      List<String> right = new ArrayList<>();
      for (int pos : perm) right.add(pairs.get(pos).right());
      p.matchLeft(pairs.stream().map(PairItem::left).toList());
      p.matchRight(right);
    }
    return p;
  }

  /**
   * Validates a submitted answer against the question and converts it to canonical form.
   * Returns null for an empty answer.
   */
  public static Answer toCanonical(long attemptId, QuestionSnapshot q, AnswerPayload payload) {
    if (payload == null) return null;
    switch (q.type()) {
      case MCQ, MSQ, TRUE_FALSE, ASSERTION -> {
        List<String> selected = payload.getSelected() == null ? List.of() : payload.getSelected();
        Set<String> valid = new LinkedHashSet<>();
        q.options().forEach(o -> valid.add(o.id()));
        Set<String> picked = new LinkedHashSet<>();
        for (String id : selected) {
          if (!valid.contains(id)) throw new BusinessRuleException("Option '" + id + "' is not part of question " + q.id() + ".");
          picked.add(id);
        }
        if (q.type() != QuestionKind.MSQ && picked.size() > 1) {
          throw new BusinessRuleException("Question " + q.id() + " takes a single option.");
        }
        return picked.isEmpty() ? null : Answer.ofSelected(new ArrayList<>(picked));
      }
      case MATCH -> {
        Map<String, Integer> m = payload.getMatches() == null ? Map.of() : payload.getMatches();
        int n = q.pairs().size();
        int[] perm = PaperShuffler.permutation(attemptId, PaperShuffler.matchKey(q.id()), n);
        Map<Integer, Integer> canonical = new HashMap<>();
        for (Map.Entry<String, Integer> e : m.entrySet()) {
          int left;
          try {
            left = Integer.parseInt(e.getKey());
          } catch (NumberFormatException ex) {
            throw new BusinessRuleException("Invalid match for question " + q.id() + ".");
          }
          Integer shown = e.getValue();
          if (shown == null) continue;
          if (left < 0 || left >= n || shown < 0 || shown >= n) {
            throw new BusinessRuleException("Invalid match for question " + q.id() + ".");
          }
          canonical.put(left, perm[shown]);
        }
        return canonical.isEmpty() ? null : Answer.ofMatches(canonical);
      }
      default -> {
        String text = payload.getText();
        if (text == null || text.isBlank()) return null;
        if (text.length() > MAX_TEXT) throw new BusinessRuleException("Answer is too long.");
        if (q.type() == QuestionKind.NUMERIC || q.type() == QuestionKind.FILL_BLANK) text = Text.clean(text);
        return Answer.ofText(text);
      }
    }
  }

  /** Canonical answer back into what this attempt's paper shows (MATCH positions re-shuffled). */
  public static AnswerPayload toDisplay(long attemptId, QuestionSnapshot q, Answer a) {
    if (a == null) return null;
    AnswerPayload p = new AnswerPayload();
    if (a.selected() != null) p.selected(new ArrayList<>(a.selected()));
    if (a.text() != null) p.text(a.text());
    if (a.matches() != null && q != null && q.type() == QuestionKind.MATCH) {
      int[] inv = PaperShuffler.inverse(PaperShuffler.permutation(attemptId, PaperShuffler.matchKey(q.id()), q.pairs().size()));
      Map<String, Integer> shown = new HashMap<>();
      a.matches().forEach((left, right) -> {
        if (right != null && right >= 0 && right < inv.length) shown.put(String.valueOf(left), inv[right]);
      });
      p.matches(shown);
    } else {
      p.matches(null);
    }
    return p;
  }

  /** Canonical answer as-is (results page: pairs are shown in key order there). */
  public static AnswerPayload toCanonicalPayload(Answer a) {
    if (a == null) return null;
    AnswerPayload p = new AnswerPayload();
    if (a.selected() != null) p.selected(new ArrayList<>(a.selected()));
    if (a.text() != null) p.text(a.text());
    if (a.matches() != null) {
      Map<String, Integer> m = new HashMap<>();
      a.matches().forEach((k, v) -> m.put(String.valueOf(k), v));
      p.matches(m);
    } else {
      p.matches(null);
    }
    return p;
  }
}
