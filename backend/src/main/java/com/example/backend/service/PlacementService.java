package com.example.backend.service;

import com.example.backend.dto.*;
import com.example.backend.entity.*;
import com.example.backend.exception.*;
import com.example.backend.repository.*;
import jakarta.validation.Validator;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@PreAuthorize("@outreachAuthorization.canCreatePlacement()")
public class PlacementService {
  private final PlacementRepository placements;
  private final OrganisationRepository organisations;
  private final DomainRepository domains;
  private final SpecialisationRepository specialisations;
  private final Validator validator;

  public PlacementService(
      PlacementRepository placements,
      OrganisationRepository organisations,
      DomainRepository domains,
      SpecialisationRepository specialisations,
      Validator validator) {
    this.placements = placements;
    this.organisations = organisations;
    this.domains = domains;
    this.specialisations = specialisations;
    this.validator = validator;
  }

  @Transactional
  public PlacementResponse create(PlacementCreateRequest request) {
    // Also validate direct service calls, not only HTTP requests.
    if (request == null) throw invalid("request", "Request is required.");
    var errors = new TreeMap<String, String>();
    validator
        .validate(request)
        .forEach(v -> errors.put(v.getPropertyPath().toString(), v.getMessage()));
    if (!errors.isEmpty())
      throw new PlacementInputException("VALIDATION_ERROR", "Invalid placement fields.", errors);
    unique(request.domainIds(), "domainIds");
    unique(request.specialisationIds(), "specialisationIds");
    var organisation =
        organisations
            .findById(request.organisationId())
            .orElseThrow(() -> reference("organisationId"));
    var selectedDomains = domains.findAllById(request.domainIds());
    if (selectedDomains.size() != request.domainIds().size()) throw reference("domainIds");
    var selectedSpecialisations = specialisations.findAllById(request.specialisationIds());
    if (selectedSpecialisations.size() != request.specialisationIds().size())
      throw reference("specialisationIds");
    var offer =
        new Placement(
            organisation,
            request.profile().strip(),
            request.description().strip(),
            request.maximumIntake(),
            request.minimumGrade());
    selectedDomains.forEach(offer::addDomain);
    selectedSpecialisations.forEach(offer::addSpecialisation);
    return PlacementResponse.from(placements.saveAndFlush(offer));
  }

  @Transactional(readOnly = true)
  public List<PlacementResponse> list() {
    return placements.findAll(org.springframework.data.domain.Sort.by("id")).stream()
        .map(PlacementResponse::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public PlacementResponse get(Long id) {
    if (id == null || id <= 0) throw invalid("id", "Must be a positive ID.");
    return PlacementResponse.from(
        placements.findById(id).orElseThrow(() -> new PlacementNotFoundException(id)));
  }

  private void unique(List<Long> ids, String field) {
    if (new HashSet<>(ids).size() != ids.size()) throw invalid(field, "IDs must be unique.");
  }

  private PlacementInputException invalid(String field, String message) {
    return new PlacementInputException("VALIDATION_ERROR", message, Map.of(field, message));
  }

  private PlacementInputException reference(String field) {
    return new PlacementInputException(
        "INVALID_REFERENCE",
        "One or more referenced records do not exist.",
        Map.of(field, "Contains an ID that does not exist."));
  }
}
