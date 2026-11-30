package com.infivitt.cbt.common.exception;

/** 422 - the request is well-formed but breaks a domain rule; the message says which. */
public class BusinessRuleException extends RuntimeException {

  public BusinessRuleException(String message) {
    super(message);
  }
}
