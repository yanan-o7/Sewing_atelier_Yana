package com.example.atelier.security;

import com.example.atelier.repository.UserRepository;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration
public class SecurityConfig {
  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http, UserRepository users) throws Exception {
    http.csrf(c -> c.csrfTokenRepository(new HttpSessionCsrfTokenRepository()))
        .securityContext(
            c -> c.securityContextRepository(new HttpSessionSecurityContextRepository()))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/api/auth/**",
                        "/api/client/catalog",
                        "/api/client/quote",
                        "/api/client/patterns",
                        "/api/client/fabrics")
                    .permitAll()
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/manager/**")
                    .hasRole("MANAGER")
                    .requestMatchers("/api/master/**")
                    .hasRole("MASTER")
                    .requestMatchers("/api/client/**")
                    .hasRole("CLIENT")
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint((q, r, x) -> r.sendError(401))
                    .accessDeniedHandler((q, r, x) -> r.sendError(403)))
        .formLogin(f -> f.disable())
        .httpBasic(b -> b.disable())
        .logout(l -> l.disable())
        .headers(
            h ->
                h.contentSecurityPolicy(
                    c ->
                        c.policyDirectives(
                            "default-src 'self'; img-src 'self'; style-src 'self' 'unsafe-inline';"
                                + " script-src 'self'; object-src 'none'; frame-ancestors 'none';"
                                + " base-uri 'self'; form-action 'self'")))
        .addFilterBefore(new ActiveUserFilter(users), UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
}
