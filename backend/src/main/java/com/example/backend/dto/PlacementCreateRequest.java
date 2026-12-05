package com.example.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import tools.jackson.databind.annotation.JsonDeserialize;

@JsonDeserialize(using = PlacementCreateRequestDeserializer.class)
public record PlacementCreateRequest(
    @NotNull @Positive Long organisationId,
    @NotBlank @Size(max = 150) String profile,
    @NotBlank @Size(max = 5000) String description,
    @NotNull List<@NotNull @Positive Long> domainIds,
    @NotNull List<@NotNull @Positive Long> specialisationIds,
    @Digits(integer = 13, fraction = 6) BigDecimal minimumGrade,
    @NotNull @Positive Integer maximumIntake) {}
