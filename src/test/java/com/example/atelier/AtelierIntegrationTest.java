package com.example.atelier;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.atelier.entity.*;
import com.example.atelier.entity.Order;
import com.example.atelier.repository.*;
import com.example.atelier.service.*;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;

/** HTTP -> security -> controller -> service -> JPA -> Liquibase-managed database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AtelierIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired UserRepository users;
  @Autowired OrderRepository orders;
  @Autowired PatternRepository patterns;
  @Autowired FabricRepository fabrics;
  @Autowired PasswordEncoder encoder;
  @Autowired OrderService service;

  @Test
  void ownPasswordCanBeChangedAndOldPasswordStopsWorking() throws Exception {
    String body =
        json.writeValueAsString(
            Map.of("currentPassword", PASSWORD, "newPassword", "New-password-456"));
    mvc.perform(
            post("/api/auth/password").with(csrf()).contentType("application/json").content(body))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/auth/password")
                .with(user(client).roles("CLIENT"))
                .with(csrf())
                .contentType("application/json")
                .content(body.replace(PASSWORD, "Wrong-password-123")))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/auth/password")
                .with(user(client).roles("CLIENT"))
                .with(csrf())
                .contentType("application/json")
                .content(body))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", client, "password", PASSWORD))))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("email", client, "password", "New-password-456"))))
        .andExpect(status().isOk());
  }

  static final String ADMIN = "atelier@admin.ru",
      MANAGER = "atelier_manager_nastya@mail.ru",
      MASTER = "atelier_sewer_maria@mail.ru",
      OTHER = "atelier_sewer_fedor@mail.ru";
  static final String PASSWORD = "Test-password-123";
  String client;

  @BeforeEach
  void setup() {
    orders.deleteAll();
    client = "client-" + UUID.randomUUID() + "@example.org";
    User u = new User();
    u.setEmail(client);
    u.setPasswordHash(encoder.encode(PASSWORD));
    u.setRole(Role.CLIENT);
    u.setActive(true);
    users.save(u);
  }

  String selection(long pattern, String print) throws Exception {
    return json.writeValueAsString(
        Map.of("patternId", pattern, "fabricId", 4, "color", "blush", "print", print, "size", "s"));
  }

  JsonNode read(MvcResult r) throws Exception {
    return json.readTree(
        r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
  }

  long create() throws Exception {
    return read(mvc.perform(
                post("/api/client/order")
                    .with(user(client).roles("CLIENT"))
                    .with(csrf())
                    .contentType("application/json")
                    .content(selection(1, "zebra")))
            .andExpect(status().isOk())
            .andReturn())
        .get("id")
        .asLong();
  }

  long id(String email) {
    return users.findByEmailIgnoreCase(email).orElseThrow().getId();
  }

  ResultActions assign(long order, String master) throws Exception {
    return mvc.perform(
        post("/api/manager/assign")
            .with(user(MANAGER).roles("MANAGER"))
            .with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(Map.of("orderId", order, "masterId", id(master)))));
  }

  @Test
  void catalogMatchesDocumentAndImagesExist() throws Exception {
    var c = read(mvc.perform(get("/api/client/catalog")).andExpect(status().isOk()).andReturn());
    assertEquals(25, c.get("patterns").size());
    assertEquals(6, c.get("fabrics").size());
    assertEquals(15, c.get("colors").size());
    assertEquals(4, c.get("prints").size());
    assertEquals(7, c.get("sizes").size());
    int[] prices = {500, 1000, 1200, 600, 1800, 700};
    double[] coefficients = {
      .3, .7, .9, .5, .8, .5, .4, 2.7, 2, 1.5, 2, 2.2, 1, 1.8, 2.5, 2, 2.1, 1.7, .8, .7, 1.1, .9,
      .5, .5, .3
    };
    Integer[] days = {
      3, 7, 7, 3, 7, 7, 3, 14, 7, 7, 14, 14, 7, 10, null, 10, 10, 7, 7, 7, 7, 7, 3, 3, 3
    };
    for (int i = 0; i < 25; i++) {
      var p = c.get("patterns").get(i);
      assertEquals(coefficients[i], p.get("consumption").asDouble());
      if (days[i] == null) assertTrue(p.get("dueDays").isNull());
      else assertEquals(days[i], p.get("dueDays").asInt());
      mvc.perform(get(p.get("imageUrl").asText())).andExpect(status().isOk());
    }
    for (int i = 0; i < 6; i++)
      assertEquals(prices[i], c.get("fabrics").get(i).get("pricePerMeter").asInt());
    assertEquals("#FF46A2", c.get("colors").get("hot pink").asText());
    mvc.perform(get("/api/client/patterns")).andExpect(status().isOk());
    mvc.perform(get("/api/client/fabrics")).andExpect(status().isOk());
  }

  @Test
  void pricingAndDatesAreCalculatedOnServer() throws Exception {
    mvc.perform(
            post("/api/client/quote")
                .with(csrf())
                .contentType("application/json")
                .content(selection(1, "")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cost").value(180));
    for (String print : Catalog.PRINTS)
      mvc.perform(
              post("/api/client/quote")
                  .with(csrf())
                  .contentType("application/json")
                  .content(selection(1, print)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.cost").value(225));
    long id = create();
    Order o = orders.findById(id).orElseThrow();
    assertEquals("225.00", o.getCost().toString());
    assertEquals(o.getCreatedDate().plusDays(3), o.getDueDate());
    assertEquals(LocalDate.now(ZoneId.of("Europe/Moscow")), o.getCreatedDate());
    mvc.perform(
            post("/api/client/order")
                .with(user(client).roles("CLIENT"))
                .with(csrf())
                .contentType("application/json")
                .content(selection(15, "")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.dueDate").isEmpty());
  }

  @Test
  void completeLifecycleAndIsolation() throws Exception {
    long order = create();
    mvc.perform(get("/api/client/orders").with(user(client).roles("CLIENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(order));
    String other = "other-" + UUID.randomUUID() + "@example.org";
    User u = new User();
    u.setEmail(other);
    u.setRole(Role.CLIENT);
    u.setActive(true);
    u.setPasswordHash(encoder.encode(PASSWORD));
    users.save(u);
    mvc.perform(get("/api/client/orders").param("email", client).with(user(other).roles("CLIENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
    mvc.perform(get("/api/master/order").with(user(MASTER).roles("MASTER")))
        .andExpect(status().isOk())
        .andExpect(content().string(""));
    assign(order, MASTER)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_WORK"));
    mvc.perform(get("/api/master/order").with(user(MASTER).roles("MASTER")))
        .andExpect(jsonPath("$.id").value(order));
    mvc.perform(
            post("/api/master/complete")
                .param("orderId", "" + order)
                .with(user(OTHER).roles("MASTER"))
                .with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/master/complete")
                .param("orderId", "" + order)
                .with(user(MASTER).roles("MASTER"))
                .with(csrf()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"));
    mvc.perform(
            post("/api/master/complete")
                .param("orderId", "" + order)
                .with(user(MASTER).roles("MASTER"))
                .with(csrf()))
        .andExpect(status().isConflict());
    mvc.perform(get("/api/master/order").with(user(MASTER).roles("MASTER")))
        .andExpect(content().string(""));
    mvc.perform(get("/api/client/orders").with(user(client).roles("CLIENT")))
        .andExpect(jsonPath("$[0].status").value("COMPLETED"));
  }

  @Test
  void assignmentRejectsBusyMastersAndInvalidStates() throws Exception {
    long first = create(), second = create();
    assign(first, MASTER).andExpect(status().isOk());
    assign(first, OTHER).andExpect(status().isConflict());
    assign(second, MASTER).andExpect(status().isConflict());
    assign(999999, OTHER).andExpect(status().isNotFound());
    assign(second, MANAGER).andExpect(status().isNotFound());
    mvc.perform(
            post("/api/master/complete")
                .param("orderId", "" + second)
                .with(user(MASTER).roles("MASTER"))
                .with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/master/complete")
                .param("orderId", "999999")
                .with(user(MASTER).roles("MASTER"))
                .with(csrf()))
        .andExpect(status().isNotFound());
  }

  @Test
  void concurrentAssignmentHasOnlyOneWinner() throws Exception {
    long a = create(), b = create(), master = id(MASTER);
    var pool = Executors.newFixedThreadPool(2);
    var start = new CountDownLatch(1);
    try {
      var tasks =
          List.of(a, b).stream()
              .map(
                  order ->
                      pool.submit(
                          () -> {
                            start.await();
                            try {
                              service.assignMaster(order, master);
                              return true;
                            } catch (org.springframework.web.server.ResponseStatusException e) {
                              return false;
                            }
                          }))
              .toList();
      start.countDown();
      int winners = 0;
      for (var task : tasks) if (task.get(20, TimeUnit.SECONDS)) winners++;
      assertEquals(1, winners);
      assertEquals(
          1, orders.findAll().stream().filter(o -> o.getStatus() == OrderStatus.IN_WORK).count());
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void managerSearchFiltersAndBusyFlags() throws Exception {
    long order = create();
    assign(order, MASTER).andExpect(status().isOk());
    mvc.perform(
            get("/api/manager/orders")
                .param("search", client.toUpperCase())
                .param("status", "IN_WORK")
                .with(user(MANAGER).roles("MANAGER")))
        .andExpect(jsonPath("$.length()").value(1));
    mvc.perform(
            get("/api/manager/orders")
                .param("status", "FORMED")
                .with(user(MANAGER).roles("MANAGER")))
        .andExpect(jsonPath("$.length()").value(0));
    mvc.perform(
            get("/api/manager/orders")
                .param("search", "' OR 1=1 --")
                .with(user(MANAGER).roles("MANAGER")))
        .andExpect(jsonPath("$.length()").value(0));
    var list =
        read(
            mvc.perform(get("/api/manager/masters").with(user(MANAGER).roles("MANAGER")))
                .andExpect(status().isOk())
                .andReturn());
    for (var m : list)
      if (m.get("id").asLong() == id(MASTER)) assertTrue(m.get("busy").asBoolean());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/api/client/orders",
        "/api/manager/orders",
        "/api/master/order",
        "/api/admin/users"
      })
  void protectedEndpointsRejectAnonymous(String url) throws Exception {
    mvc.perform(get(url)).andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/api/admin/users", "/api/manager/orders", "/api/master/order"})
  void clientsCannotUseEmployeeFunctions(String url) throws Exception {
    mvc.perform(get(url).with(user(client).roles("CLIENT"))).andExpect(status().isForbidden());
  }

  @Test
  void csrfIsRequiredAndRealSessionWorks() throws Exception {
    mvc.perform(
            post("/api/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", client, "password", PASSWORD))))
        .andExpect(status().isForbidden());
    var tokenResult = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
    var session = (MockHttpSession) tokenResult.getRequest().getSession();
    var token = read(tokenResult);
    mvc.perform(
            post("/api/auth/login")
                .session(session)
                .header(token.get("header").asText(), token.get("token").asText())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", client, "password", PASSWORD))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
    mvc.perform(get("/api/auth/me").session(session)).andExpect(jsonPath("$.email").value(client));
    mvc.perform(get("/api/client/orders").session(session)).andExpect(status().isOk());
    mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isOk());
    mvc.perform(get("/api/auth/me")).andExpect(content().json("{}"));
  }

  @Test
  void registrationValidationAndPasswordChecks() throws Exception {
    String email = "new-" + UUID.randomUUID() + "@example.org";
    String credentials = json.writeValueAsString(Map.of("email", email, "password", PASSWORD));
    mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType("application/json")
                .content(credentials))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("CLIENT"));
    assertTrue(
        encoder.matches(
            PASSWORD, users.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()));
    mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType("application/json")
                .content(credentials))
        .andExpect(status().isConflict());
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("email", email, "password", "incorrect-password"))))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("email", "missing@example.org", "password", PASSWORD))))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType("application/json")
                .content("{\"email\":\"<script>alert(1)</script>\",\"password\":\"short\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void staffCrudSearchStatisticsAndSessionRevocation() throws Exception {
    String email = "staff-" + UUID.randomUUID() + "@example.org";
    var payload = Map.of("email", email, "password", PASSWORD, "role", "MASTER");
    long staff =
        read(mvc.perform(
                    post("/api/admin/users")
                        .with(user(ADMIN).roles("ADMIN"))
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn())
            .get("id")
            .asLong();
    mvc.perform(
            post("/api/admin/users")
                .with(user(ADMIN).roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(payload)))
        .andExpect(status().isConflict());
    mvc.perform(
            get("/api/admin/users")
                .param("search", email.toUpperCase())
                .with(user(ADMIN).roles("ADMIN")))
        .andExpect(jsonPath("$.length()").value(1));
    mvc.perform(get("/api/admin/statistics").with(user(ADMIN).roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.users").value(users.findByActiveTrueOrderByEmailAsc().size()));
    var edit = new HashMap<String, Object>();
    edit.put("email", email);
    edit.put("role", "MANAGER");
    edit.put("password", null);
    mvc.perform(
            put("/api/admin/users/" + staff)
                .with(user(ADMIN).roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(edit)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("MANAGER"));
    mvc.perform(get("/api/master/order").with(user(email).roles("MASTER")))
        .andExpect(status().isUnauthorized());
    edit.put("email", "changed-" + email);
    edit.put("password", "Changed-password-123");
    mvc.perform(
            put("/api/admin/users/" + staff)
                .with(user(ADMIN).roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(edit)))
        .andExpect(status().isOk());
    mvc.perform(delete("/api/admin/users/" + staff).with(user(ADMIN).roles("ADMIN")).with(csrf()))
        .andExpect(status().isOk());
    assertFalse(users.findById(staff).orElseThrow().getActive());
    mvc.perform(get("/api/manager/orders").with(user("changed-" + email).roles("MANAGER")))
        .andExpect(status().isUnauthorized());
    mvc.perform(delete("/api/admin/users/" + staff).with(user(ADMIN).roles("ADMIN")).with(csrf()))
        .andExpect(status().isNotFound());
  }

  @Test
  void staffMutationGuards() throws Exception {
    long order = create();
    assign(order, MASTER).andExpect(status().isOk());
    mvc.perform(
            delete("/api/admin/users/" + id(MASTER)).with(user(ADMIN).roles("ADMIN")).with(csrf()))
        .andExpect(status().isConflict());
    mvc.perform(
            delete("/api/admin/users/" + id(ADMIN)).with(user(ADMIN).roles("ADMIN")).with(csrf()))
        .andExpect(status().isBadRequest());
    mvc.perform(
            delete("/api/admin/users/" + id(client)).with(user(ADMIN).roles("ADMIN")).with(csrf()))
        .andExpect(status().isBadRequest());
    for (String role : List.of("CLIENT", "ADMIN"))
      mvc.perform(
              post("/api/admin/users")
                  .with(user(ADMIN).roles("ADMIN"))
                  .with(csrf())
                  .contentType("application/json")
                  .content(
                      json.writeValueAsString(
                          Map.of("email", "x@example.org", "password", PASSWORD, "role", role))))
          .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/admin/users")
                .with(user(ADMIN).roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content("{\"email\":\"x@example.org\",\"role\":\"MASTER\"}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            put("/api/admin/users/" + id(OTHER))
                .with(user(ADMIN).roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", MANAGER, "role", "MASTER"))))
        .andExpect(status().isConflict());
  }

  @Test
  void invalidSelectionsAndUnknownRoutes() throws Exception {
    for (String body :
        List.of(
            "{}",
            selection(1, "bad"),
            selection(1, "").replace("blush", "<script>"),
            selection(1, "").replace("\"s\"", "\"xxx\""),
            "not-json"))
      mvc.perform(
              post("/api/client/quote").with(csrf()).contentType("application/json").content(body))
          .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/client/quote")
                .with(csrf())
                .contentType("application/json")
                .content(selection(999999, "")))
        .andExpect(status().isNotFound());
    mvc.perform(
            post("/api/client/quote")
                .with(csrf())
                .contentType("application/json")
                .content(selection(1, "").replace("\"fabricId\":4", "\"fabricId\":99999")))
        .andExpect(status().isNotFound());
    mvc.perform(
            get("/api/manager/orders")
                .param("status", "INVALID")
                .with(user(MANAGER).roles("MANAGER")))
        .andExpect(status().isBadRequest());
    mvc.perform(post("/api/master/complete").with(user(MASTER).roles("MASTER")).with(csrf()))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/not-a-page")).andExpect(status().isNotFound());
    mvc.perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Security-Policy"));
    mvc.perform(get("/about.html")).andExpect(status().isOk());
  }
}
