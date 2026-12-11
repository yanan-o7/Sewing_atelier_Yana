package com.example.atelier.security;

import com.example.atelier.repository.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class ActiveUserFilter extends OncePerRequestFilter {
  private final UserRepository users;

  public ActiveUserFilter(UserRepository users) {
    this.users = users;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest q, HttpServletResponse r, FilterChain chain)
      throws ServletException, IOException {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.isAuthenticated()) {
      var u = users.findByEmailIgnoreCase(auth.getName());
      if (u.isEmpty()
          || !u.get().getActive()
          || auth.getAuthorities().stream()
              .noneMatch(a -> a.getAuthority().equals("ROLE_" + u.get().getRole()))) {
        SecurityContextHolder.clearContext();
        if (q.getSession(false) != null) q.getSession(false).invalidate();
      }
    }
    chain.doFilter(q, r);
  }
}
