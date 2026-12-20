package com.infivitt.cbt.questionbank.service;

import com.infivitt.cbt.api.questionbank.model.Bloom;
import com.infivitt.cbt.api.questionbank.model.Difficulty;
import com.infivitt.cbt.api.questionbank.model.MatchPair;
import com.infivitt.cbt.api.questionbank.model.NumericAnswer;
import com.infivitt.cbt.api.questionbank.model.QuestionOption;
import com.infivitt.cbt.api.questionbank.model.QuestionRequest;
import com.infivitt.cbt.api.questionbank.model.QuestionResponse;
import com.infivitt.cbt.api.questionbank.model.QuestionReviewStatus;
import com.infivitt.cbt.api.questionbank.model.QuestionType;
import com.infivitt.cbt.common.util.Times;
import com.infivitt.cbt.questionbank.db.QuestionEntity;
import com.infivitt.cbt.questionbank.domain.QuestionSnapshot;
import java.util.ArrayList;

public final class QuestionMapper {

  private QuestionMapper() {}

  public static QuestionResponse toResponse(QuestionEntity q, String authorName) {
    return new QuestionResponse()
        .id(q.getId())
        .subjectId(q.getSubjectId())
        .chapterId(q.getChapterId())
        .topic(q.getTopic())
        .type(QuestionType.valueOf(q.getType().name()))
        .text(q.getText())
        .reason(q.getReason())
        .options(q.getOptions().stream().map(o -> new QuestionOption().id(o.id()).text(o.text())).toList())
        .correct(new ArrayList<>(q.getCorrect()))
        .answerText(q.getAnswerText())
        .numeric(q.getNumericValue() == null ? null : new NumericAnswer().value(q.getNumericValue()).tolerance(q.getNumericTolerance()))
        .pairs(q.getPairs().stream().map(p -> new MatchPair().left(p.left()).right(p.right())).toList())
        .explanation(q.getExplanation())
        .difficulty(Difficulty.valueOf(q.getDifficulty().name()))
        .marks(q.getMarks())
        .negative(q.getNegative())
        .bloom(q.getBloom() == null ? null : Bloom.valueOf(q.getBloom().name()))
        .tags(new ArrayList<>(q.getTags()))
        .createdBy(q.getCreatedByTeacherId())
        .createdByName(authorName)
        .reviewStatus(QuestionReviewStatus.valueOf(q.getReviewStatus().name()))
        .reviewNote(q.getReviewNote())
        .reviewedByName(q.getReviewedByName())
        .reviewedAt(Times.toOffset(q.getReviewedAt()))
        .createdAt(Times.toOffset(q.getCreatedAt()))
        .updatedAt(Times.toOffset(q.getUpdatedAt()));
  }

  /** Request built from an existing question - used to duplicate it through the same validation. */
  public static QuestionRequest toRequest(QuestionEntity q) {
    QuestionResponse r = toResponse(q, null);
    return new QuestionRequest()
        .subjectId(r.getSubjectId())
        .chapterId(r.getChapterId())
        .topic(r.getTopic())
        .type(r.getType())
        .text(r.getText())
        .reason(r.getReason())
        .options(new ArrayList<>(r.getOptions()))
        .correct(new ArrayList<>(r.getCorrect()))
        .answerText(r.getAnswerText())
        .numeric(r.getNumeric())
        .pairs(new ArrayList<>(r.getPairs()))
        .explanation(r.getExplanation())
        .difficulty(r.getDifficulty())
        .marks(r.getMarks())
        .negative(r.getNegative())
        .bloom(r.getBloom())
        .tags(new ArrayList<>(r.getTags()));
  }

  public static QuestionSnapshot toSnapshot(QuestionEntity q) {
    return new QuestionSnapshot(
        q.getId(),
        q.getSubjectId(),
        q.getChapterId(),
        q.getTopic(),
        q.getType(),
        q.getText(),
        q.getReason(),
        java.util.List.copyOf(q.getOptions()),
        java.util.List.copyOf(q.getCorrect()),
        q.getAnswerText(),
        q.getNumericValue(),
        q.getNumericTolerance(),
        java.util.List.copyOf(q.getPairs()),
        q.getExplanation(),
        capitalized(q.getDifficulty().name()),
        q.getMarks(),
        q.getNegative(),
        q.isDeleted());
  }

  private static String capitalized(String s) {
    return s.charAt(0) + s.substring(1).toLowerCase();
  }
}
