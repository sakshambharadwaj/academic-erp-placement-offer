package com.example.backend.dto;

import static com.example.backend.dto.PlacementOptions.*;

import com.example.backend.entity.Placement;
import java.math.BigDecimal;
import java.util.*;

public record PlacementResponse(
    Long id,
    OrganisationOption organisation,
    String profile,
    String description,
    List<DomainOption> domains,
    List<SpecialisationOption> specialisations,
    BigDecimal minimumGrade,
    Integer maximumIntake) {
  public static PlacementResponse from(Placement p) {
    return new PlacementResponse(
        p.getId(),
        OrganisationOption.from(p.getOrganisation()),
        p.getProfile(),
        p.getDescription(),
        p.getEligibleDomains().stream()
            .map(DomainOption::from)
            .sorted(Comparator.comparing(DomainOption::id))
            .toList(),
        p.getEligibleSpecialisations().stream()
            .map(SpecialisationOption::from)
            .sorted(Comparator.comparing(SpecialisationOption::id))
            .toList(),
        p.getMinimumGrade(),
        p.getIntake());
  }
}
