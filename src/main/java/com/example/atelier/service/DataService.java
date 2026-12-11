package com.example.atelier.service;

import com.example.atelier.dto.Requests.*;
import com.example.atelier.entity.*;
import com.example.atelier.repository.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class DataService {
  private final PatternRepository patterns;
  private final FabricRepository fabrics;
  private final UserRepository users;
  private final OrderRepository orders;
  private final PasswordEncoder encoder;
  private static final Logger log = LoggerFactory.getLogger(DataService.class);

  public DataService(
      PatternRepository p,
      FabricRepository f,
      UserRepository u,
      OrderRepository o,
      PasswordEncoder e) {
    patterns = p;
    fabrics = f;
    users = u;
    orders = o;
    encoder = e;
  }

  public List<Pattern> getPatterns() {
    return patterns.findAll(org.springframework.data.domain.Sort.by("id"));
  }

  public List<Fabric> getFabrics() {
    return fabrics.findAll(org.springframework.data.domain.Sort.by("id"));
  }

  public User user(String email) {
    return users
        .findByEmailIgnoreCase(email)
        .filter(User::getActive)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Войдите в аккаунт"));
  }

  public User register(Credentials c) {
    return create(c.email(), c.password(), Role.CLIENT);
  }

  private User create(String email, String password, Role role) {
    String normalized = email.trim().toLowerCase(Locale.ROOT);
    if (users.findByEmailIgnoreCase(normalized).isPresent())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Почта уже существует");
    if (password == null || password.length() < 10 || password.length() > 72)
      throw new IllegalArgumentException("Пароль: от 10 до 72 символов");
    User u = new User();
    u.setEmail(normalized);
    u.setPasswordHash(encoder.encode(password));
    u.setRole(role);
    u.setActive(true);
    users.save(u);
    log.info("User created id={} role={}", u.getId(), role);
    return u;
  }

  public List<User> users(String search) {
    return users.findByActiveTrueOrderByEmailAsc().stream()
        .filter(u -> u.getEmail().contains(search.trim().toLowerCase(Locale.ROOT)))
        .toList();
  }

  private void staffRole(Role r) {
    if (r != Role.MASTER && r != Role.MANAGER)
      throw new IllegalArgumentException("Допустимы роли мастера и менеджера");
  }

  public User addStaff(Staff s) {
    staffRole(s.role());
    return create(s.email(), s.password(), s.role());
  }

  public User editStaff(Long id, Staff s) {
    staffRole(s.role());
    User u = editable(id);
    String email = s.email().trim().toLowerCase(Locale.ROOT);
    users
        .findByEmailIgnoreCase(email)
        .filter(x -> !x.getId().equals(id))
        .ifPresent(
            x -> {
              throw new ResponseStatusException(HttpStatus.CONFLICT, "Почта уже существует");
            });
    u.setEmail(email);
    u.setRole(s.role());
    if (s.password() != null) u.setPasswordHash(encoder.encode(s.password()));
    log.info("Staff updated id={}", id);
    return u;
  }

  private User editable(Long id) {
    User u =
        users
            .lock(id)
            .filter(User::getActive)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Сотрудник не найден"));
    staffRole(u.getRole());
    if (orders.existsByMasterIdAndStatus(id, OrderStatus.IN_WORK))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "У мастера есть активный заказ");
    return u;
  }

  public void removeStaff(Long id) {
    User u = editable(id);
    u.setActive(false);
    log.info("Staff deactivated id={}", id);
  }

  public void changePassword(String email, PasswordChange change) {
    User u = user(email);
    if (!encoder.matches(change.currentPassword(), u.getPasswordHash())) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверный текущий пароль");
    }
    u.setPasswordHash(encoder.encode(change.newPassword()));
    log.info("Password changed userId={}", u.getId());
  }

  public Map<String, Long> statistics() {
    var all = users("");
    return Map.of(
        "users",
        (long) all.size(),
        "clients",
        all.stream().filter(u -> u.getRole() == Role.CLIENT).count(),
        "managers",
        all.stream().filter(u -> u.getRole() == Role.MANAGER).count(),
        "masters",
        all.stream().filter(u -> u.getRole() == Role.MASTER).count(),
        "orders",
        orders.count());
  }
}
