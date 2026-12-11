package com.example.atelier.configuration;

import com.example.atelier.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class InitialPasswords implements ApplicationRunner {
  private final UserRepository users;
  private final PasswordEncoder encoder;
  private final String password;

  public InitialPasswords(
      UserRepository u, PasswordEncoder e, @Value("${atelier.bootstrap-password:}") String p) {
    users = u;
    encoder = e;
    password = p;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    var pending =
        users.findAll().stream()
            .filter(u -> u.getPasswordHash().equals("!UNINITIALIZED!"))
            .toList();
    if (pending.isEmpty()) return;
    if (password.length() < 10 || password.length() > 72)
      throw new IllegalStateException(
          "Set BOOTSTRAP_PASSWORD (10-72 characters) for initial staff accounts");
    pending.forEach(u -> u.setPasswordHash(encoder.encode(password)));
  }
}
