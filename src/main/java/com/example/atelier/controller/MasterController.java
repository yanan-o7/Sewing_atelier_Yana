package com.example.atelier.controller;

import com.example.atelier.entity.Order;
import com.example.atelier.service.OrderService;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/master")
public class MasterController {
  private final OrderService orders;

  public MasterController(OrderService o) {
    orders = o;
  }

  @GetMapping("/order")
  public Order order(Principal p) {
    return orders.getMasterOrder(p.getName());
  }

  @PostMapping("/complete")
  public Order complete(@RequestParam Long orderId, Principal p) {
    return orders.completeOrder(orderId, p.getName());
  }
}
