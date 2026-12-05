package com.careerflow.application.dto;

import com.careerflow.domain.entities.EmploymentType;
import com.careerflow.domain.entities.WorkMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record JobPostingRequest(
        @NotNull(message = "Company ID is required") UUID companyId,
        @NotBlank(message = "Title is required") @Size(max = 180) String title,
        @NotBlank(message = "Description is required") String description,
        @Size(max = 180) String location,
        @NotNull(message = "Work mode is required") WorkMode workMode,
        @NotNull(message = "Employment type is required") EmploymentType employmentType,
        @PositiveOrZero BigDecimal salaryMin,
        @PositiveOrZero BigDecimal salaryMax,
        List<String> skills,
        /** Challenges of the same company; null keeps the current links, an empty list removes them. */
        List<UUID> challengeIds
) {
}
