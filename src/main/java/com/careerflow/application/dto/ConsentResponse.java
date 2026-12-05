package com.careerflow.application.dto;

import java.time.LocalDateTime;

public record ConsentResponse(
        String acceptedVersion,
        LocalDateTime acceptedAt,
        String currentVersion,
        boolean upToDate
) {
}
