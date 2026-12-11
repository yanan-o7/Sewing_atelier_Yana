package com.example.atelier.controller;

import com.example.atelier.dto.Requests.Credentials;
import com.example.atelier.dto.Requests.PasswordChange;
import com.example.atelier.entity.User;
import com.example.atelier.service.DataService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final DataService data;
  private final PasswordEncoder encoder;

  public AuthController(DataService d, PasswordEncoder e) {
    data = d;
    encoder = e;
  }

  @GetMapping("/csrf")
  public Map<String, String> csrf(CsrfToken t) {
    return Map.of("token", t.getToken(), "header", t.getHeaderName());
  }

  @PostMapping("/register")
  public User register(
      @Valid @RequestBody Credentials c, HttpServletRequest q, HttpServletResponse r) {
    return signIn(data.register(c), q, r);
  }

  @PostMapping("/login")
  public User login(
      @Valid @RequestBody Credentials c, HttpServletRequest q, HttpServletResponse r) {
    User u = data.user(c.email().trim());
    if (!encoder.matches(c.password(), u.getPasswordHash()))
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверная почта или пароль");
    return signIn(u, q, r);
  }

  private User signIn(User u, HttpServletRequest q, HttpServletResponse r) {
    q.getSession();
    q.changeSessionId();
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new UsernamePasswordAuthenticationToken(
            u.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole()))));
    SecurityContextHolder.setContext(context);
    new HttpSessionSecurityContextRepository().saveContext(context, q, r);
    return u;
  }

  @GetMapping("/me")
  public Object me(java.security.Principal p) {
    return p == null ? Map.of() : data.user(p.getName());
  }

  @PostMapping("/logout")
  public Map<String, String> logout(HttpServletRequest q) {
    if (q.getSession(false) != null) q.getSession(false).invalidate();
    SecurityContextHolder.clearContext();
    return Map.of("message", "Вы вышли");
  }

  @PostMapping("/password")
  public Map<String, String> password(
      @Valid @RequestBody PasswordChange change,
      java.security.Principal principal,
      HttpServletRequest request) {
    if (principal == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Войдите в аккаунт");
    }
    data.changePassword(principal.getName(), change);
    logout(request);
    return Map.of("message", "Пароль изменён. Войдите заново.");
  }
}
