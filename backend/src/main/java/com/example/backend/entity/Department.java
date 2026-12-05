package com.example.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "departments")
public class Department {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "department_id")
  private Long id;

  private String name;
  private Integer capacity;

  protected Department() {}

  public Department(String name, Integer capacity) {
    this.name = name;
    this.capacity = capacity;
  }

  public Long getId() {
    return id;
  }
}
