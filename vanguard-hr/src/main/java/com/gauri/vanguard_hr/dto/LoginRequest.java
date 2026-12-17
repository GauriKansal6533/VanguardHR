package com.gauri.vanguard_hr.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Enter your username or email.") String username,
        @NotBlank(message = "Enter your password.") String password) {
}