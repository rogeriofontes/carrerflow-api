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

        /** Optional; accepts formatted (00.000.000/0000-00) or digits only. */
        @Size(max = 18)
        String cnpj
) {
}
