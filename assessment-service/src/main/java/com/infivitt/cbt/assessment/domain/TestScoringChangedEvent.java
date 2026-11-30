package com.infivitt.cbt.assessment.domain;

/** Published when a setting that affects scores (negative marking) changes on a test with attempts. */
public record TestScoringChangedEvent(Long testId) {}
