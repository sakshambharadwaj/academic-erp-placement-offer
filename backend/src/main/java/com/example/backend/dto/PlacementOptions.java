package com.example.backend.dto;

import com.example.backend.entity.*;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class PlacementOptions {
  private PlacementOptions() {}

  public record OrganisationOption(Long id, String name) {
    public static OrganisationOption from(Organisation o) {
      return new OrganisationOption(o.getId(), o.getName());
    }
  }

  public record DomainOption(Long id, String label) {
    public static DomainOption from(Domain d) {
      String label =
          Stream.of(d.getProgram(), d.getBatch(), d.getQualification())
              .filter(Objects::nonNull)
              .filter(s -> !s.isBlank())
              .collect(Collectors.joining(" · "));
      return new DomainOption(d.getId(), label.isEmpty() ? "Domain #" + d.getId() : label);
    }
  }

  public record SpecialisationOption(Long id, String code, String name) {
    public static SpecialisationOption from(Specialisation s) {
      return new SpecialisationOption(s.getId(), s.getCode(), s.getName());
    }
  }
}
