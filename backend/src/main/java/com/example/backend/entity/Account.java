package com.example.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "accounts",
    uniqueConstraints = @UniqueConstraint(columnNames = {"google_issuer", "google_subject"}))
public class Account {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 254)
  private String email;

  @Column(length = 255)
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private AccountRole role;

  @Column(name = "google_issuer")
  private String googleIssuer;

  @Column(name = "google_subject")
  private String googleSubject;

  @Column(nullable = false, columnDefinition = "bigint default 0")
  private long securityVersion;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "employee_id", unique = true)
  private Employee employee;

  public String getGoogleIssuer() {
    return googleIssuer;
  }

  public String getGoogleSubject() {
    return googleSubject;
  }

  public long getSecurityVersion() {
    return securityVersion;
  }

  public Employee getEmployee() {
    return employee;
  }

  public void setEmployee(Employee employee) {
    this.employee = employee;
  }

  public void bindGoogle(String issuer, String subject) {
    googleIssuer = issuer;
    googleSubject = subject;
    securityVersion++;
  }

  public void revokeSessions() {
    securityVersion++;
  }

  protected Account() {}

  public Account(String email, String passwordHash, AccountRole role) {
    this.email = email;
    this.passwordHash = passwordHash;
    if (this.role != role) securityVersion++;
    this.role = role;
  }

  public Long getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public AccountRole getRole() {
    return role;
  }

  public void setPasswordHash(String passwordHash) {
    if (this.passwordHash != null && !java.util.Objects.equals(this.passwordHash, passwordHash))
      securityVersion++;
    this.passwordHash = passwordHash;
  }

  public void setRole(AccountRole role) {
    if (this.role != role) securityVersion++;
    this.role = role;
  }
}
