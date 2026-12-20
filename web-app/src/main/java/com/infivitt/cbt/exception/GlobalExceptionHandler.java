package com.infivitt.cbt.exception;

import com.infivitt.cbt.common.exception.AccountLockedException;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.exception.DuplicateValueException;
import com.infivitt.cbt.common.exception.ForbiddenOperationException;
import com.infivitt.cbt.common.exception.InvalidCredentialsException;
import com.infivitt.cbt.common.exception.NotFoundException;
import com.infivitt.cbt.common.model.ErrorDetailResponse;
import com.infivitt.cbt.common.model.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Every error leaves the API in one shape - {@code {statusCode, errors:[{status, message}]}} - with
 * a message a person can act on. Client mistakes are logged at WARN without a stack trace; only
 * genuine server failures are logged at ERROR.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final String FAILED = "FAILED";

  @ExceptionHandler(NotFoundException.class)
  public ResponseEntity<ErrorDetailResponse> notFound(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.NOT_FOUND, req, ex, ex.getMessage());
  }

  @ExceptionHandler(ForbiddenOperationException.class)
  public ResponseEntity<ErrorDetailResponse> forbiddenOp(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.FORBIDDEN, req, ex, ex.getMessage());
  }

  @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
  public ResponseEntity<ErrorDetailResponse> accessDenied(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.FORBIDDEN, req, ex, "You don't have access to this.");
  }

  @ExceptionHandler({InvalidCredentialsException.class, io.jsonwebtoken.JwtException.class})
  public ResponseEntity<ErrorDetailResponse> unauthorized(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.UNAUTHORIZED, req, ex, ex.getMessage());
  }

  @ExceptionHandler(AccountLockedException.class)
  public ResponseEntity<ErrorDetailResponse> locked(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.LOCKED, req, ex, ex.getMessage());
  }

  @ExceptionHandler(DuplicateValueException.class)
  public ResponseEntity<ErrorDetailResponse> duplicate(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.CONFLICT, req, ex, ex.getMessage());
  }

  @ExceptionHandler(BusinessRuleException.class)
  public ResponseEntity<ErrorDetailResponse> rule(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.UNPROCESSABLE_ENTITY, req, ex, ex.getMessage());
  }

  /** A database constraint said no - usually a delete of something still referenced. */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorDetailResponse> integrity(HttpServletRequest req, DataIntegrityViolationException ex) {
    String detail = String.valueOf(ex.getMostSpecificCause().getMessage()).toLowerCase();
    String message;
    if (detail.contains("foreign key")) {
      message = "This record is still used by other records, so it can't be removed.";
    } else if (detail.contains("unique") || detail.contains("duplicate")) {
      message = "A record with the same value already exists.";
    } else if (detail.contains("value too long")) {
      message = "One of the values is longer than allowed.";
    } else {
      message = "The change conflicts with existing data and was not saved.";
    }
    return client(HttpStatus.CONFLICT, req, ex, message);
  }

  @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
  public ResponseEntity<ErrorDetailResponse> tooLarge(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.PAYLOAD_TOO_LARGE, req, ex, "The file is larger than 20 MB.");
  }

  @ExceptionHandler({ObjectOptimisticLockingFailureException.class, PessimisticLockingFailureException.class})
  public ResponseEntity<ErrorDetailResponse> concurrent(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.CONFLICT, req, ex, "Someone else changed this at the same time. Reload and try again.");
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorDetailResponse> invalidBody(HttpServletRequest req, MethodArgumentNotValidException ex) {
    List<ErrorResponse> errors = ex.getBindingResult().getFieldErrors().stream()
        .map(f -> new ErrorResponse(FAILED, f.getField() + ": " + f.getDefaultMessage()))
        .toList();
    log.warn("422 on {} {}: {}", req.getMethod(), req.getRequestURI(), errors);
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
        .body(new ErrorDetailResponse(HttpStatus.UNPROCESSABLE_ENTITY.value(), errors));
  }

  @ExceptionHandler({HandlerMethodValidationException.class, ConstraintViolationException.class})
  public ResponseEntity<ErrorDetailResponse> invalidParams(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.UNPROCESSABLE_ENTITY, req, ex, "One or more parameters are out of range.");
  }

  @ExceptionHandler({
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class,
    HttpMessageNotReadableException.class,
    IllegalArgumentException.class
  })
  public ResponseEntity<ErrorDetailResponse> badRequest(HttpServletRequest req, Exception ex) {
    String msg = ex instanceof MissingServletRequestParameterException m
        ? "Missing parameter: " + m.getParameterName()
        : ex instanceof MethodArgumentTypeMismatchException t
            ? "Invalid value for " + t.getName()
            : "The request could not be read.";
    return client(HttpStatus.BAD_REQUEST, req, ex, msg);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ErrorDetailResponse> noRoute(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.NOT_FOUND, req, ex, "Not found.");
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ErrorDetailResponse> wrongMethod(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.METHOD_NOT_ALLOWED, req, ex, "That action isn't supported here.");
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ErrorDetailResponse> mediaType(HttpServletRequest req, Exception ex) {
    return client(HttpStatus.UNSUPPORTED_MEDIA_TYPE, req, ex, "Send the request body as application/json.");
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorDetailResponse> unexpected(HttpServletRequest req, Exception ex) {
    log.error("500 on {} {}", req.getMethod(), req.getRequestURI(), ex);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(new ErrorDetailResponse(500, new ErrorResponse(FAILED, "An unexpected error occurred.")));
  }

  private static ResponseEntity<ErrorDetailResponse> client(HttpStatus status, HttpServletRequest req, Exception ex, String message) {
    log.warn("{} on {} {}: {}", status.value(), req.getMethod(), req.getRequestURI(), ex.getMessage());
    return ResponseEntity.status(status)
        .body(new ErrorDetailResponse(status.value(), new ErrorResponse(FAILED, message)));
  }
}
