package com.example.atelier;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(
    exclude =
        org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
            .class)
public class AtelierApplication {
  public static void main(String[] args) {
    SpringApplication.run(AtelierApplication.class, args);
  }
}
