package com.example.backend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(
    name = "specialisation",
    uniqueConstraints = @UniqueConstraint(name = "uk_specialisation_code", columnNames = "code"))
public class Specialisation {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "specialisation_id")
  private Long id;

  @NotNull
  @Column(nullable = false)
  private String code;

  private String name;

  @Column(columnDefinition = "text")
  private String description;

  @Column(name = "academic_year")
  private Integer year;

  @Column(name = "credits_required")
  private Integer creditsRequired;

  protected Specialisation() {}

  public Specialisation(
      String code, String name, String description, Integer year, Integer creditsRequired) {
    this.code = code;
    this.name = name;
    this.description = description;
    this.year = year;
    this.creditsRequired = creditsRequired;
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public Integer getYear() {
    return year;
  }

  public Integer getCreditsRequired() {
    return creditsRequired;
  }
}
