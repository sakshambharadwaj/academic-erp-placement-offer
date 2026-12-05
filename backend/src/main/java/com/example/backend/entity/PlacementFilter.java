package com.example.backend.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Check;

@Entity
@Table(
    name = "placement_filter",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_filter_domain",
          columnNames = {"placement_id", "domain"}),
      @UniqueConstraint(
          name = "uk_filter_specialisation",
          columnNames = {"placement_id", "specialisation"})
    },
    indexes = {
      @Index(name = "ix_filter_placement", columnList = "placement_id"),
      @Index(name = "ix_filter_domain", columnList = "domain"),
      @Index(name = "ix_filter_specialisation", columnList = "specialisation")
    })
@Check(
    name = "ck_filter_one_dimension",
    constraints =
        "(domain IS NOT NULL AND specialisation IS NULL) OR (domain IS NULL AND specialisation IS"
            + " NOT NULL)")
public class PlacementFilter {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "placement_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_filter_placement"))
  private Placement placement;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "domain", foreignKey = @ForeignKey(name = "fk_filter_domain"))
  private Domain domain;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "specialisation", foreignKey = @ForeignKey(name = "fk_filter_specialisation"))
  private Specialisation specialisation;

  protected PlacementFilter() {}

  static PlacementFilter forDomain(Placement placement, Domain domain) {
    var f = new PlacementFilter();
    f.placement = placement;
    f.domain = domain;
    return f;
  }

  static PlacementFilter forSpecialisation(Placement placement, Specialisation specialisation) {
    var f = new PlacementFilter();
    f.placement = placement;
    f.specialisation = specialisation;
    return f;
  }

  public Long getId() {
    return id;
  }

  public Placement getPlacement() {
    return placement;
  }

  public Domain getDomain() {
    return domain;
  }

  public Specialisation getSpecialisation() {
    return specialisation;
  }
}
