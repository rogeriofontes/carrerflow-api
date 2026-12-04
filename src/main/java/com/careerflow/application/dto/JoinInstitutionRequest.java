package com.careerflow.application.dto;

import jakarta.validation.constraints.NotBlank;

public record JoinInstitutionRequest(
        @NotBlank(message = "Invite code is required")
        String inviteCode
) {
}
