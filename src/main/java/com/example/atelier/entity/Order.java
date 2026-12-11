package com.example.atelier.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "orders")
public class Order {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  public Long getId() {
    return id;
  }

  @ManyToOne(optional = false)
  @JoinColumn(nullable = false)
  private User client;

  public User getClient() {
    return client;
  }

  public void setClient(User value) {
    this.client = value;
  }

  @ManyToOne(optional = false)
  @JoinColumn(nullable = false)
  private Pattern pattern;

  public Pattern getPattern() {
    return pattern;
  }

  public void setPattern(Pattern value) {
    this.pattern = value;
  }

  @ManyToOne(optional = false)
  @JoinColumn(nullable = false)
  private Fabric fabric;

  public Fabric getFabric() {
    return fabric;
  }

  public void setFabric(Fabric value) {
    this.fabric = value;
  }

  @ManyToOne private User master;

  public User getMaster() {
    return master;
  }

  public void setMaster(User value) {
    this.master = value;
  }

  @Column(nullable = false)
  private String color;

  public String getColor() {
    return color;
  }

  public void setColor(String value) {
    this.color = value;
  }

  @Column(nullable = false)
  private String print;

  public String getPrint() {
    return print;
  }

  public void setPrint(String value) {
    this.print = value;
  }

  @Column(nullable = false)
  private String size;

  public String getSize() {
    return size;
  }

  public void setSize(String value) {
    this.size = value;
  }

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal cost;

  public BigDecimal getCost() {
    return cost;
  }

  public void setCost(BigDecimal value) {
    this.cost = value;
  }

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private OrderStatus status;

  public OrderStatus getStatus() {
    return status;
  }

  public void setStatus(OrderStatus value) {
    this.status = value;
  }

  @Column(nullable = false)
  private LocalDate createdDate;

  public LocalDate getCreatedDate() {
    return createdDate;
  }

  public void setCreatedDate(LocalDate value) {
    this.createdDate = value;
  }

  private LocalDate dueDate;

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate value) {
    this.dueDate = value;
  }

  @Version private Long version;

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long value) {
    this.version = value;
  }
}
