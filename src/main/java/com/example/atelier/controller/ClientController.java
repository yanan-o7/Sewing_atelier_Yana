package com.example.atelier.controller;

import com.example.atelier.dto.Requests.Selection;
import com.example.atelier.entity.*;
import com.example.atelier.service.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/client")
public class ClientController {
  private final DataService data;
  private final OrderService orders;

  public ClientController(DataService d, OrderService o) {
    data = d;
    orders = o;
  }

  @GetMapping("/patterns")
  public List<Pattern> patterns() {
    return data.getPatterns();
  }

  @GetMapping("/fabrics")
  public List<Fabric> fabrics() {
    return data.getFabrics();
  }

  @GetMapping("/catalog")
  public Map<String, Object> catalog() {
    return Map.of(
        "patterns",
        patterns(),
        "fabrics",
        fabrics(),
        "colors",
        Catalog.COLORS,
        "prints",
        Catalog.PRINTS,
        "sizes",
        Catalog.SIZES);
  }

  @PostMapping("/quote")
  public Map<String, Object> quote(@Valid @RequestBody Selection s) {
    return Map.of("cost", orders.calculateCost(s));
  }

  @PostMapping("/order")
  public Order create(@Valid @RequestBody Selection s, Principal p) {
    return orders.createOrder(p.getName(), s);
  }

  @GetMapping("/orders")
  public List<Order> orders(Principal p) {
    return orders.getClientOrders(p.getName());
  }
}
