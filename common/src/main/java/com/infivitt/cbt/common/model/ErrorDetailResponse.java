package com.infivitt.cbt.common.model;

import java.util.List;

/** Error body for every non-2xx response: the same shape across all modules. */
public record ErrorDetailResponse(int statusCode, List<ErrorResponse> errors) {

  public ErrorDetailResponse(int statusCode, ErrorResponse error) {
    this(statusCode, List.of(error));
  }
}
