package com.careerflow.application.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record JobApplicationRequest(
        UUID userId,
        UUID jobPostingId,
        UUID companyId,
        @Size(max = 180) String position,
        LocalDate appliedAt,
        @Size(max = 2000) String notes
) {
}
