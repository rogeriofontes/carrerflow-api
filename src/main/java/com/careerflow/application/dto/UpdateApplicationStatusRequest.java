package com.careerflow.application.dto;

import com.careerflow.domain.entities.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApplicationStatusRequest(
        @NotNull(message = "Status is required") ApplicationStatus status
) {
}
