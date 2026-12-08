package com.example.backend.controller;

import com.example.backend.dto.*;
import com.example.backend.service.PlacementService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/placements")
public class PlacementController {
  private final PlacementService service;

  public PlacementController(PlacementService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<PlacementResponse> create(
      @Valid @RequestBody PlacementCreateRequest request) {
    var response = service.create(request);
    return ResponseEntity.created(URI.create("/api/placements/" + response.id())).body(response);
  }

  @GetMapping
  public java.util.List<PlacementResponse> list() {
    return service.list();
  }

  @GetMapping("/{id}")
  public PlacementResponse get(@PathVariable Long id) {
    return service.get(id);
  }
}
