package com.infivitt.cbt.common.exception;

/** 403 - authenticated, but this caller may not do this; the message says why. */
public class ForbiddenOperationException extends RuntimeException {

  public ForbiddenOperationException(String message) {
    super(message);
  }
}
