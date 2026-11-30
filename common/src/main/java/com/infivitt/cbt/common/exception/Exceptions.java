package com.infivitt.cbt.common.exception;

/** Shorthands used across services. */
public final class Exceptions {

  private Exceptions() {}

  public static NotFoundException notFound(String what, Object id) {
    return new NotFoundException(what + " not found: " + id);
  }

  public static BusinessRuleException rule(String message) {
    return new BusinessRuleException(message);
  }

  public static ForbiddenOperationException forbidden(String message) {
    return new ForbiddenOperationException(message);
  }
}
