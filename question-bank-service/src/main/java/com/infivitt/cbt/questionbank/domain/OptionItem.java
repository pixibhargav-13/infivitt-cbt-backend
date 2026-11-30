package com.infivitt.cbt.questionbank.domain;

/** One choice of an option-based question. {@code id} is stable within the question ("a", "b"...). */
public record OptionItem(String id, String text) {}
