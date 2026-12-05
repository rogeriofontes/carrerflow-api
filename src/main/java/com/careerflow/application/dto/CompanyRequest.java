package com.careerflow.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompanyRequest(
        @NotBlank(message = "Company name is required")
        String name,

        @NotBlank(message = "Segment is required")
        String segment,

        String description,

        String website,

        /** Optional; formatted or digits only. On update, null keeps the current value and blank clears it. */
        @Size(max = 18)
        String cnpj
) {
}
