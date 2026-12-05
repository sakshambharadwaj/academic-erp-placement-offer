package com.example.backend.exception;

import java.util.Map;

public class PlacementInputException extends RuntimeException {
  private final String code;
  private final Map<String, String> fieldErrors;

  public PlacementInputException(String code, String message, Map<String, String> fields) {
    super(message);
    this.code = code;
    this.fieldErrors = Map.copyOf(fields);
  }

  public String getCode() {
    return code;
  }

  public Map<String, String> getFieldErrors() {
    return fieldErrors;
  }
}
