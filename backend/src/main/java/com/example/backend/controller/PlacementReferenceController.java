package com.example.backend.controller;

import com.example.backend.dto.PlacementOptions.*;
import com.example.backend.service.PlacementReferenceService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/placement-options")
public class PlacementReferenceController {
  private final PlacementReferenceService service;

  public PlacementReferenceController(PlacementReferenceService service) {
    this.service = service;
  }

  @GetMapping("/organisations")
  public List<OrganisationOption> organisations() {
    return service.organisations();
  }

  @GetMapping("/domains")
  public List<DomainOption> domains() {
    return service.domains();
  }

  @GetMapping("/specialisations")
  public List<SpecialisationOption> specialisations() {
    return service.specialisations();
  }
}
