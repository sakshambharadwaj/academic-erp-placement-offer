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
    return ResponseEntity.badRequest().body(new ApiError("VALIDATION_ERROR", message));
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

  @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
  public ResponseEntity<ApiError> handleIntegrity(
      org.springframework.dao.DataIntegrityViolationException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("DATA_CONFLICT", "The request conflicts with an existing record."));
  }

  public record ApiError(String code, String message) {}
}
