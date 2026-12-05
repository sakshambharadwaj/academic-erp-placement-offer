package com.example.backend.exception;

public class PlacementNotFoundException extends RuntimeException {
  public PlacementNotFoundException(Long id) {
    super("Placement with ID " + id + " was not found.");
  }
}
