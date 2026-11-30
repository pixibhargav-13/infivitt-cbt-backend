package com.infivitt.cbt.questionbank.domain;

/**
 * Published (inside the transaction) when a question's answer key, type or marks change, so the exam
 * module can re-score submitted attempts that include it.
 */
public record QuestionScoringChangedEvent(Long questionId) {}
