package com.gauri.vanguard_hr.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank(message = "Enter your organization name.")
        @Size(max = 120, message = "Use 120 characters or fewer.") String organizationName,

        @NotBlank(message = "Enter your full name.")
        @Size(max = 120, message = "Use 120 characters or fewer.") String fullName,

        @NotBlank(message = "Enter your work email.")
        @Email(message = "Enter a valid email address.") String email,

        @NotBlank(message = "Choose a password.")
        @Size(min = 8, max = 72, message = "Use 8 to 72 characters.") String password) {
}