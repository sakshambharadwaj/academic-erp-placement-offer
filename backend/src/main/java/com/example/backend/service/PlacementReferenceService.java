package com.example.backend.service;

import com.example.backend.dto.PlacementOptions.*;
import com.example.backend.repository.*;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@PreAuthorize("@outreachAuthorization.canCreatePlacement()")
public class PlacementReferenceService {
  private final OrganisationRepository organisations;
  private final DomainRepository domains;
  private final SpecialisationRepository specialisations;

  public PlacementReferenceService(
      OrganisationRepository organisations,
      DomainRepository domains,
      SpecialisationRepository specialisations) {
    this.organisations = organisations;
    this.domains = domains;
    this.specialisations = specialisations;
  }

  public List<OrganisationOption> organisations() {
    return organisations.findAll(Sort.by("name", "id")).stream()
        .map(OrganisationOption::from)
        .toList();
  }

  public List<DomainOption> domains() {
    return domains.findAll(Sort.by("program", "batch", "qualification", "id")).stream()
        .map(DomainOption::from)
        .toList();
  }

  public List<SpecialisationOption> specialisations() {
    return specialisations.findAll(Sort.by("code", "id")).stream()
        .map(SpecialisationOption::from)
        .toList();
  }
}
