package com.example.backend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;
import org.hibernate.annotations.Check;

@Entity
@Table(
    name = "placement",
    indexes = @Index(name = "ix_placement_organisation", columnList = "organisation"))
@Check(name = "ck_placement_intake", constraints = "intake > 0")
public class Placement {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "organisation",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_placement_organisation"))
  private Organisation organisation;

  @NotBlank
  @Column(nullable = false, columnDefinition = "text")
  private String profile;

  @NotBlank
  @Column(nullable = false, columnDefinition = "text")
  private String description;

  @NotNull
  @Positive
  @Column(nullable = false)
  private Integer intake;

  // Storage precision only; no business grade range has been supplied.
  @Digits(integer = 13, fraction = 6)
  @Column(name = "minimum_grade", precision = 19, scale = 6)
  private BigDecimal minimumGrade;

  @OneToMany(mappedBy = "placement", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<PlacementFilter> filters = new ArrayList<>();

  protected Placement() {}

  public Placement(
      Organisation organisation,
      String profile,
      String description,
      Integer intake,
      BigDecimal minimumGrade) {
    this.organisation = organisation;
    this.profile = profile;
    this.description = description;
    this.intake = intake;
    this.minimumGrade = minimumGrade;
  }

  public void addDomain(Domain domain) {
    filters.add(PlacementFilter.forDomain(this, Objects.requireNonNull(domain)));
  }

  public void addSpecialisation(Specialisation specialisation) {
    filters.add(PlacementFilter.forSpecialisation(this, Objects.requireNonNull(specialisation)));
  }

  public void clearFilters() {
    filters.clear();
  }

  public Long getId() {
    return id;
  }

  public Organisation getOrganisation() {
    return organisation;
  }

  public String getProfile() {
    return profile;
  }

  public String getDescription() {
    return description;
  }

  public Integer getIntake() {
    return intake;
  }

  public BigDecimal getMinimumGrade() {
    return minimumGrade;
  }

  public List<PlacementFilter> getFilters() {
    return Collections.unmodifiableList(filters);
  }

  // Empty lists mean unrestricted, not an empty eligible population.
  public List<Domain> getEligibleDomains() {
    return filters.stream().map(PlacementFilter::getDomain).filter(Objects::nonNull).toList();
  }

  public List<Specialisation> getEligibleSpecialisations() {
    return filters.stream()
        .map(PlacementFilter::getSpecialisation)
        .filter(Objects::nonNull)
        .toList();
  }
}
