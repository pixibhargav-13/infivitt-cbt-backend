package com.infivitt.cbt.common.exception;

/** 423 - too many failed sign-ins; the account is locked for a while. */
public class AccountLockedException extends RuntimeException {

  public AccountLockedException(String message) {
    super(message);
  }
}
