package com.example.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "domains")
public class Domain {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "domain_id")
  private Long id;

  private String program;
  private String batch;
  private Integer capacity;
  private String qualification;

  protected Domain() {}

  public Domain(String program, String batch, Integer capacity, String qualification) {
    this.program = program;
    this.batch = batch;
    this.capacity = capacity;
    this.qualification = qualification;
  }

  public Long getId() {
    return id;
  }

  public String getProgram() {
    return program;
  }

  public String getBatch() {
    return batch;
  }

  public Integer getCapacity() {
    return capacity;
  }

  public String getQualification() {
    return qualification;
  }
}
