package com.careerflow.application.dto;

import jakarta.validation.constraints.NotBlank;

public record InstitutionRequest(
        @NotBlank(message = "Institution name is required")
        String name,
        String description,
        String website
) {
}
