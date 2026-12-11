package com.example.atelier.controller;

import com.example.atelier.dto.Requests.Staff;
import com.example.atelier.entity.User;
import com.example.atelier.service.DataService;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
  private final DataService data;

  public AdminController(DataService d) {
    data = d;
  }

  @GetMapping("/users")
  public List<User> users(@RequestParam(defaultValue = "") String search) {
    return data.users(search);
  }

  @GetMapping("/statistics")
  public Map<String, Long> statistics() {
    return data.statistics();
  }

  @PostMapping("/users")
  public User add(@Valid @RequestBody Staff s) {
    return data.addStaff(s);
  }

  @PutMapping("/users/{id}")
  public User edit(@PathVariable Long id, @Valid @RequestBody Staff s) {
    return data.editStaff(id, s);
  }

  @DeleteMapping("/users/{id}")
  public void remove(@PathVariable Long id) {
    data.removeStaff(id);
  }
}
