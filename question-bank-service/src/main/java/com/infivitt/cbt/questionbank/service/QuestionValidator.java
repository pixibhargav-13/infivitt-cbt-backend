package com.infivitt.cbt.questionbank.service;

import com.infivitt.cbt.api.questionbank.model.MatchPair;
import com.infivitt.cbt.api.questionbank.model.QuestionOption;
import com.infivitt.cbt.api.questionbank.model.QuestionRequest;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.questionbank.db.QuestionEntity;
import com.infivitt.cbt.questionbank.domain.OptionItem;
import com.infivitt.cbt.questionbank.domain.PairItem;
import com.infivitt.cbt.questionbank.domain.QuestionKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Turns a {@link QuestionRequest} into entity fields, enforcing the rules of its type and dropping
 * fields the type doesn't use (so a question changed from MCQ to NUMERIC doesn't keep stale options).
 * Pure - no database access - so bulk import can validate every row before saving any.
 */
public final class QuestionValidator {

  private QuestionValidator() {}

  public static void apply(QuestionEntity q, QuestionRequest req) {
    QuestionKind type = QuestionKind.valueOf(req.getType().name());
    String text = Text.clean(req.getText());
    if (text == null) throw new BusinessRuleException("Question text is required.");
    double marks = req.getMarks() == null ? 0 : req.getMarks();
    double negative = req.getNegative() == null ? 0 : req.getNegative();
    if (marks <= 0) throw new BusinessRuleException("Marks must be more than 0.");
    if (negative < 0) throw new BusinessRuleException("Negative marks can't be below 0.");
    if (negative > marks) throw new BusinessRuleException("Negative marks can't exceed the question's marks.");
    if (type.isManual() && negative > 0) {
      throw new BusinessRuleException("Short and long answers are marked by a teacher and can't carry negative marks.");
    }

    q.setType(type);
    q.setText(text);
    q.setTopic(Text.clean(req.getTopic()));
    q.setExplanation(Text.clean(req.getExplanation()));
    q.setDifficulty(QuestionEntity.Difficulty.valueOf(req.getDifficulty().name()));
    q.setBloom(req.getBloom() == null ? null : QuestionEntity.Bloom.valueOf(req.getBloom().name()));
    q.setMarks(marks);
    q.setNegative(negative);
    q.setTags(tags(req.getTags()));

    // Reset every type-specific field, then fill only what this type uses.
    q.setReason(null);
    q.setOptions(new ArrayList<>());
    q.setCorrect(new ArrayList<>());
    q.setAnswerText(null);
    q.setNumericValue(null);
    q.setNumericTolerance(null);
    q.setPairs(new ArrayList<>());

    switch (type) {
      case MCQ -> optionBased(q, req, 2, 1, 1);
      case MSQ -> optionBased(q, req, 2, 1, Integer.MAX_VALUE);
      case TRUE_FALSE -> {
        if (req.getOptions() == null || req.getOptions().isEmpty()) {
          req.setOptions(List.of(new QuestionOption().id("t").text("True"), new QuestionOption().id("f").text("False")));
        }
        optionBased(q, req, 2, 1, 1);
        if (q.getOptions().size() != 2) throw new BusinessRuleException("True/False questions have exactly two options.");
      }
      case ASSERTION -> {
        String reason = Text.clean(req.getReason());
        if (reason == null) throw new BusinessRuleException("Assertion-reason questions need the reason statement.");
        q.setReason(reason);
        optionBased(q, req, 2, 1, 1);
      }
      case FILL_BLANK -> {
        String answers = Text.clean(req.getAnswerText());
        if (answers == null || answers.replace("|", "").isBlank()) {
          throw new BusinessRuleException("Fill in the blank needs at least one accepted answer (separate alternatives with |).");
        }
        q.setAnswerText(answers);
      }
      case NUMERIC -> {
        if (req.getNumeric() == null || req.getNumeric().getValue() == null) {
          throw new BusinessRuleException("Numeric questions need the correct value.");
        }
        double tolerance = req.getNumeric().getTolerance() == null ? 0 : req.getNumeric().getTolerance();
        if (tolerance < 0) throw new BusinessRuleException("Tolerance can't be negative.");
        q.setNumericValue(req.getNumeric().getValue());
        q.setNumericTolerance(tolerance);
      }
      case MATCH -> {
        List<PairItem> pairs = new ArrayList<>();
        if (req.getPairs() != null) {
          for (MatchPair p : req.getPairs()) {
            String l = Text.clean(p.getLeft());
            String r = Text.clean(p.getRight());
            if (l == null || r == null) throw new BusinessRuleException("Every match pair needs both a left and a right item.");
            pairs.add(new PairItem(l, r));
          }
        }
        if (pairs.size() < 2) throw new BusinessRuleException("Match the following needs at least two pairs.");
        q.setPairs(pairs);
      }
      case SHORT, LONG -> q.setAnswerText(Text.clean(req.getAnswerText()));
    }
  }

  private static void optionBased(QuestionEntity q, QuestionRequest req, int minOptions, int minCorrect, int maxCorrect) {
    List<OptionItem> options = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    if (req.getOptions() != null) {
      for (QuestionOption o : req.getOptions()) {
        String id = Text.clean(o.getId());
        String text = Text.clean(o.getText());
        if (id == null || text == null) throw new BusinessRuleException("Every option needs an id and text.");
        if (!ids.add(id)) throw new BusinessRuleException("Option id '" + id + "' is used twice.");
        options.add(new OptionItem(id, text));
      }
    }
    if (options.size() < minOptions) {
      throw new BusinessRuleException("This question type needs at least " + minOptions + " options.");
    }
    Set<String> correct = new LinkedHashSet<>();
    if (req.getCorrect() != null) {
      for (String c : req.getCorrect()) {
        String id = Text.clean(c);
        if (id == null) continue;
        if (!ids.contains(id)) throw new BusinessRuleException("Correct answer '" + id + "' is not one of the options.");
        correct.add(id);
      }
    }
    if (correct.size() < minCorrect) throw new BusinessRuleException("Mark the correct option.");
    if (correct.size() > maxCorrect) throw new BusinessRuleException("This question type has exactly one correct option.");
    q.setOptions(options);
    q.setCorrect(new ArrayList<>(correct));
  }

  private static List<String> tags(List<String> raw) {
    Set<String> out = new LinkedHashSet<>();
    if (raw != null) {
      for (String t : raw) {
        String c = Text.clean(t);
        if (c != null) out.add(c.toLowerCase(Locale.ROOT));
      }
    }
    return new ArrayList<>(out);
  }
}
