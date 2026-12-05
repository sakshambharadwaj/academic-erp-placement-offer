package com.example.backend.exception;

import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

  @ExceptionHandler(CourseNotFoundException.class)
  public ResponseEntity<ApiError> handleNotFound(CourseNotFoundException exception) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ApiError("COURSE_NOT_FOUND", exception.getMessage()));
  }

  @ExceptionHandler(CourseConflictException.class)
  public ResponseEntity<ApiError> handleConflict(CourseConflictException exception) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("COURSE_CONFLICT", exception.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
    String message =
        exception.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .collect(Collectors.joining("; "));
    var fields = new java.util.TreeMap<String, String>();
    exception
        .getBindingResult()
        .getFieldErrors()
        .forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
    return ResponseEntity.badRequest().body(new ApiError("VALIDATION_ERROR", message, fields));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiError> handleMalformedRequest(
      HttpMessageNotReadableException exception) {
    return ResponseEntity.badRequest()
        .body(new ApiError("MALFORMED_REQUEST", "Request body is missing or invalid."));
  }

  @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
  public ResponseEntity<ApiError> handleStatus(
      org.springframework.web.server.ResponseStatusException ex) {
    return ResponseEntity.status(ex.getStatusCode())
        .body(
            new ApiError(
                "REQUEST_REJECTED", ex.getReason() == null ? "Request rejected." : ex.getReason()));
  }

  @ExceptionHandler({
    org.springframework.dao.DataIntegrityViolationException.class,
    org.hibernate.exception.ConstraintViolationException.class
  })
  public ResponseEntity<ApiError> handleIntegrity(RuntimeException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("DATA_CONFLICT", "The request conflicts with an existing record."));
  }

  @ExceptionHandler(PlacementInputException.class)
  public ResponseEntity<ApiError> placementInput(PlacementInputException e) {
    return ResponseEntity.badRequest()
        .body(new ApiError(e.getCode(), e.getMessage(), e.getFieldErrors()));
  }

  @ExceptionHandler(PlacementNotFoundException.class)
  public ResponseEntity<ApiError> placementMissing(PlacementNotFoundException e) {
    return ResponseEntity.status(404).body(new ApiError("PLACEMENT_NOT_FOUND", e.getMessage()));
  }

  @ExceptionHandler(
      org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiError> invalidPath(Exception e) {
    return ResponseEntity.badRequest()
        .body(new ApiError("VALIDATION_ERROR", "Invalid path parameter."));
  }

  @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
  public ResponseEntity<ApiError> constraintValidation(
      jakarta.validation.ConstraintViolationException e) {
    return ResponseEntity.badRequest()
        .body(new ApiError("VALIDATION_ERROR", "Invalid field values."));
  }

  @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
  public ResponseEntity<ApiError> denied(Exception e) {
    return ResponseEntity.status(403).body(new ApiError("FORBIDDEN", "Access is denied."));
  }

  @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
  public ResponseEntity<ApiError> unauthenticated(Exception e) {
    return ResponseEntity.status(401).body(new ApiError("UNAUTHENTICATED", "Sign in to continue."));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> unexpected(Exception e) {
    // Preserve framework 4xx statuses instead of turning routing/media errors into 500.
    if (e instanceof org.springframework.web.ErrorResponse error) {
      return ResponseEntity.status(error.getStatusCode())
          .body(new ApiError("REQUEST_REJECTED", "Request could not be processed."));
    }
    return ResponseEntity.internalServerError()
        .body(new ApiError("INTERNAL_ERROR", "An unexpected server error occurred."));
  }

  public record ApiError(
      String code,
      String message,
      @com.fasterxml.jackson.annotation.JsonInclude(
              com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
          java.util.Map<String, String> fieldErrors) {
    public ApiError(String code, String message) {
      this(code, message, null);
    }
  }
}
