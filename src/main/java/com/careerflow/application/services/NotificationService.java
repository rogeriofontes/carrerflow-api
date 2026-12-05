package com.careerflow.application.services;

import com.careerflow.application.dto.NotificationResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.Notification;
import com.careerflow.domain.entities.NotificationType;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.events.EmailRequestedEvent;
import com.careerflow.domain.repositories.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** In-app notifications, mirrored by e-mail to active users. */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    private static final int MAX_TITLE_LENGTH = 255;

    public void notify(User recipient, NotificationType type, String rawTitle, String message) {
        notify(recipient, type, rawTitle, message, null);
    }

    public void notify(User recipient, NotificationType type, String rawTitle, String message,
                       java.util.UUID subjectUserId) {
        if (!recipient.isActive()) {
            return;
        }
        String title = rawTitle.length() > MAX_TITLE_LENGTH ? rawTitle.substring(0, MAX_TITLE_LENGTH - 3) + "..." : rawTitle;
        notificationRepository.save(Notification.builder()
                .user(recipient)
                .type(type)
                .title(title)
                .message(message)
                .subjectUserId(subjectUserId)
                .build());
        if (recipient.isActive()) {
            eventPublisher.publishEvent(new EmailRequestedEvent(recipient.getEmail(),
                    "[CareerFlow] " + title, message));
        }
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> findMine(User actor, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = unreadOnly
                ? notificationRepository.findByUserIdAndReadAtIsNull(actor.getId(), pageable)
                : notificationRepository.findByUserId(actor.getId(), pageable);
        return page.map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long countUnread(User actor) {
        return notificationRepository.countByUserIdAndReadAtIsNull(actor.getId());
    }

    public NotificationResponse markRead(User actor, UUID id) {
        Notification notification = notificationRepository.findByIdAndUserId(id, actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
        }
        return NotificationResponse.from(notification);
    }

    public int markAllRead(User actor) {
        return notificationRepository.markAllRead(actor.getId(), LocalDateTime.now());
    }
}
