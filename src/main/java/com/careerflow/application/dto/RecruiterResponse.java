package com.careerflow.application.dto;

import com.careerflow.domain.entities.User;

import java.util.UUID;

public record RecruiterResponse(UUID userId, String name, String email, boolean owner) {

    public static RecruiterResponse from(User user, boolean owner) {
        return new RecruiterResponse(user.getId(), user.getName(), user.getEmail(), owner);
    }
}
