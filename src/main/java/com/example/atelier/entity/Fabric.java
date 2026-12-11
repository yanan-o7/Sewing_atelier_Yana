package com.example.atelier.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "fabrics")
public class Fabric {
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
  private BigDecimal pricePerMeter;

  public BigDecimal getPricePerMeter() {
    return pricePerMeter;
  }

  public void setPricePerMeter(BigDecimal value) {
    this.pricePerMeter = value;
  }

  private String imageUrl;

  public String getImageUrl() {
    return imageUrl;
  }

  public void setImageUrl(String value) {
    this.imageUrl = value;
  }
}
