package com.example.atelier.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "patterns")
public class Pattern {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  public Long getId() {
    return id;
  }

  @Column(nullable = false)
  private String name;

  public String getName() {
    return name;
  }

  public void setName(String value) {
    this.name = value;
  }

  @Column(nullable = false, precision = 10, scale = 2)
  private BigDecimal consumption;

  public BigDecimal getConsumption() {
    return consumption;
  }

  public void setConsumption(BigDecimal value) {
    this.consumption = value;
  }

  private Integer dueDays;

  public Integer getDueDays() {
    return dueDays;
  }

  public void setDueDays(Integer value) {
    this.dueDays = value;
  }

  private String imageUrl;

  public String getImageUrl() {
    return imageUrl;
  }

  public void setImageUrl(String value) {
    this.imageUrl = value;
  }
}
