package com.example.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "employees")
public class Employee {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "employee_id")
  private Long id;

  @Column(name = "first_name")
  private String firstName;

  @Column(name = "last_name")
  private String lastName;

  @Column(nullable = false, unique = true, length = 254)
  private String email;

  private String title;

  @Column(name = "photograph_path")
  private String photographPath;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "department")
  private Department department;

  protected Employee() {}

  public Employee(String email, Department department) {
    this.email = email;
    this.department = department;
  }

  public Long getId() {
    return id;
  }

  public Department getDepartment() {
    return department;
  }

  public void setDepartment(Department department) {
    this.department = department;
  }
}
