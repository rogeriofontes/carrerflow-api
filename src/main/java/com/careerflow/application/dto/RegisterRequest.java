package com.careerflow.application.dto;

import com.careerflow.domain.valueobjects.Role;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Name is required")
        String name,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, message = "Password must be at least 8 characters")
        String password,

        Role role,

        @NotNull(message = "Terms of use and privacy policy must be accepted")
        @AssertTrue(message = "Terms of use and privacy policy must be accepted")
        Boolean acceptTerms
) {
}
