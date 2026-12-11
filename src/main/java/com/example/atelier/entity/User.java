package com.example.atelier.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class User {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  public Long getId() {
    return id;
  }

  @Column(nullable = false, unique = true)
  private String email;

  public String getEmail() {
    return email;
  }

  public void setEmail(String value) {
    this.email = value;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  @Column(nullable = false)
  private String passwordHash;

  public String getPasswordHash() {
    return passwordHash;
  }

  public void setPasswordHash(String value) {
    this.passwordHash = value;
  }

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Role role;

  public Role getRole() {
    return role;
  }

  public void setRole(Role value) {
    this.role = value;
  }

  @Column(nullable = false)
  private boolean active;

  public boolean getActive() {
    return active;
  }

  public void setActive(boolean value) {
    this.active = value;
  }
}
