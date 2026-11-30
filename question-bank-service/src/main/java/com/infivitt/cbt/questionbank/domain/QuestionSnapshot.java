package com.infivitt.cbt.questionbank.domain;

import java.util.List;

/**
 * Immutable copy of a question - everything the assessment and exam modules need to build a paper
 * and score answers, without handing them a managed entity.
 */
public record QuestionSnapshot(
    Long id,
    Long subjectId,
    Long chapterId,
    String topic,
    QuestionKind type,
    String text,
    String reason,
    List<OptionItem> options,
    List<String> correct,
    String answerText,
    Double numericValue,
    Double numericTolerance,
    List<PairItem> pairs,
    String explanation,
    String difficulty,
    double marks,
    double negative,
    boolean deleted) {}
