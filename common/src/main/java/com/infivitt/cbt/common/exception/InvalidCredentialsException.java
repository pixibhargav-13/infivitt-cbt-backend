package com.infivitt.cbt.common.exception;

/** 401 - sign-in or token refresh failed. */
public class InvalidCredentialsException extends RuntimeException {

  public InvalidCredentialsException(String message) {
    super(message);
  }
}
