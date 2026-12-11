package com.example.atelier.controller;

import com.example.atelier.dto.Requests.Assignment;
import com.example.atelier.entity.*;
import com.example.atelier.service.OrderService;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/manager")
public class ManagerController {
  private final OrderService orders;

  public ManagerController(OrderService o) {
    orders = o;
  }

  @GetMapping("/orders")
  public List<Order> orders(
      @RequestParam(defaultValue = "") String search,
      @RequestParam(required = false) OrderStatus status) {
    return orders.getAllOrders(search, status);
  }

  @GetMapping("/masters")
  public List<Map<String, Object>> masters() {
    return orders.masters();
  }

  @PostMapping("/assign")
  public Order assign(@Valid @RequestBody Assignment a) {
    return orders.assignMaster(a.orderId(), a.masterId());
  }
}
