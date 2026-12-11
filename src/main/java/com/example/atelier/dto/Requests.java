package com.example.atelier.dto;

import com.example.atelier.entity.Role;
import jakarta.validation.constraints.*;

public final class Requests {
  public record Credentials(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(min = 10, max = 72) String password) {}

  public record Selection(
      @NotNull @Positive Long patternId,
      @NotNull @Positive Long fabricId,
      @NotBlank String color,
      @NotNull String print,
      @NotBlank String size) {}

  public record Staff(
      @NotBlank @Email @Size(max = 254) String email,
      @NotNull Role role,
      @Size(min = 10, max = 72) String password) {}

  public record Assignment(@NotNull @Positive Long orderId, @NotNull @Positive Long masterId) {}

  public record PasswordChange(
      @NotBlank @Size(min = 10, max = 72) String currentPassword,
      @NotBlank @Size(min = 10, max = 72) String newPassword) {}
}
