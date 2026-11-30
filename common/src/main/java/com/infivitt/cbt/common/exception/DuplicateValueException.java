package com.infivitt.cbt.common.exception;

/** 409 - a value that must be unique is already taken. */
public class DuplicateValueException extends RuntimeException {

  public DuplicateValueException(String message) {
    super(message);
  }
}
