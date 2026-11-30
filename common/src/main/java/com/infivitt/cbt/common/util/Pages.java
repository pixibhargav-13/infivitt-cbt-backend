package com.infivitt.cbt.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Clamps client paging input so a missing or silly value can't ask for the whole table. */
public final class Pages {

  public static final int DEFAULT_SIZE = 50;
  public static final int MAX_SIZE = 1000;

  private Pages() {}

  public static PageRequest of(Integer page, Integer size, Sort sort) {
    int p = page == null || page < 0 ? 0 : page;
    int s = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    return PageRequest.of(p, s, sort);
  }
}
