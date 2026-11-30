package com.infivitt.cbt.common.exception;

/** 404 - the addressed record does not exist, or is not visible to the caller. */
public class NotFoundException extends RuntimeException {

  public NotFoundException(String message) {
    super(message);
  }
}
