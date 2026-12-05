package com.careerflow.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record RecruiterRequest(@NotBlank @Email String email) {
}
