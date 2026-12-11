package com.example.atelier.service;

import com.example.atelier.dto.Requests.Selection;
import com.example.atelier.entity.*;
import com.example.atelier.repository.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class OrderService {
  private final PatternRepository patterns;
  private final FabricRepository fabrics;
  private final UserRepository users;
  private final OrderRepository orders;
  private final DataService data;
  private static final Logger log = LoggerFactory.getLogger(OrderService.class);

  public OrderService(
      PatternRepository p, FabricRepository f, UserRepository u, OrderRepository o, DataService d) {
    patterns = p;
    fabrics = f;
    users = u;
    orders = o;
    data = d;
  }

  private Pattern pattern(Long id) {
    return patterns
        .findById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Выкройка не найдена"));
  }

  private Fabric fabric(Long id) {
    return fabrics
        .findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ткань не найдена"));
  }

  public BigDecimal calculateCost(Selection s) {
    if (!Catalog.COLORS.containsKey(s.color())
        || !Catalog.SIZES.contains(s.size())
        || (!s.print().isEmpty() && !Catalog.PRINTS.contains(s.print())))
      throw new IllegalArgumentException("Выберите цвет, размер и допустимый принт");
    return pattern(s.patternId())
        .getConsumption()
        .multiply(fabric(s.fabricId()).getPricePerMeter())
        .multiply(new BigDecimal(s.print().isEmpty() ? "1" : "1.25"))
        .setScale(2, RoundingMode.HALF_UP);
  }

  public Order createOrder(String email, Selection s) {
    BigDecimal cost = calculateCost(s);
    User client = data.user(email);
    if (client.getRole() != Role.CLIENT)
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Заказы доступны клиентам");
    Pattern p = pattern(s.patternId());
    Order o = new Order();
    o.setClient(client);
    o.setPattern(p);
    o.setFabric(fabric(s.fabricId()));
    o.setColor(s.color());
    o.setPrint(s.print());
    o.setSize(s.size());
    o.setCost(cost);
    o.setStatus(OrderStatus.FORMED);
    o.setCreatedDate(LocalDate.now(ZoneId.of("Europe/Moscow")));
    if (p.getDueDays() != null) o.setDueDate(o.getCreatedDate().plusDays(p.getDueDays()));
    orders.save(o);
    log.info("Order created id={} clientId={}", o.getId(), client.getId());
    return o;
  }

  public List<Order> getClientOrders(String email) {
    return orders.findByClientIdOrderByIdDesc(data.user(email).getId());
  }

  public List<Order> getAllOrders(String email, OrderStatus status) {
    return orders.findAllByOrderByIdDesc().stream()
        .filter(o -> o.getClient().getEmail().contains(email.trim().toLowerCase(Locale.ROOT)))
        .filter(o -> status == null || o.getStatus() == status)
        .toList();
  }

  public List<Map<String, Object>> masters() {
    return data.users("").stream()
        .filter(u -> u.getRole() == Role.MASTER)
        .map(
            u ->
                Map.<String, Object>of(
                    "id",
                    u.getId(),
                    "email",
                    u.getEmail(),
                    "busy",
                    orders.existsByMasterIdAndStatus(u.getId(), OrderStatus.IN_WORK)))
        .toList();
  }

  public Order assignMaster(Long orderId, Long masterId) {
    User m =
        users
            .lock(masterId)
            .filter(User::getActive)
            .filter(u -> u.getRole() == Role.MASTER)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Мастер не найден"));
    Order o = locked(orderId);
    if (o.getStatus() != OrderStatus.FORMED)
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Можно назначать только оформленные заказы");
    if (orders.existsByMasterIdAndStatus(masterId, OrderStatus.IN_WORK))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Мастер занят");
    o.setMaster(m);
    o.setStatus(OrderStatus.IN_WORK);
    log.info("Order assigned id={} masterId={}", orderId, masterId);
    return o;
  }

  private Order locked(Long id) {
    return orders
        .lock(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Заказ не найден"));
  }

  public Order getMasterOrder(String email) {
    return orders
        .findByMasterIdAndStatus(data.user(email).getId(), OrderStatus.IN_WORK)
        .orElse(null);
  }

  public Order completeOrder(Long id, String email) {
    Order o = locked(id);
    if (o.getMaster() == null || !o.getMaster().getId().equals(data.user(email).getId()))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Заказ назначен другому мастеру");
    if (o.getStatus() != OrderStatus.IN_WORK)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Заказ уже завершён");
    o.setStatus(OrderStatus.COMPLETED);
    log.info("Order completed id={}", id);
    return o;
  }
}
