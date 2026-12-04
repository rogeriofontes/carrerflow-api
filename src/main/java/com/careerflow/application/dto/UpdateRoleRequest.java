package com.careerflow.application.dto;

import com.careerflow.domain.valueobjects.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(
        @NotNull(message = "Role is required")
        Role role
) {
}
