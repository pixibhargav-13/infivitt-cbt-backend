package com.infivitt.cbt.questionbank.domain;

/** One row of a MATCH question: {@code left[i]} matches {@code right[i]} in the answer key. */
public record PairItem(String left, String right) {}
