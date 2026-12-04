package com.careerflow.application.dto;

import java.util.UUID;

/** {@code inviteCode} is only returned to the institution itself and admins. */
public record InstitutionResponse(
        UUID id,
        UUID userId,
        String name,
        String description,
        String website,
        String inviteCode,
        long studentCount
) {
}
