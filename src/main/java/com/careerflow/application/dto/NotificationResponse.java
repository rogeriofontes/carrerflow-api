package com.careerflow.application.dto;

import com.careerflow.domain.entities.Notification;
import com.careerflow.domain.entities.NotificationType;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        String title,
        String message,
        boolean read,
        LocalDateTime readAt,
        LocalDateTime createdAt
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                n.getReadAt() != null, n.getReadAt(), n.getCreatedDate());
    }
}
