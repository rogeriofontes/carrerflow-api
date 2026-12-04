package com.careerflow.application.services;

import com.careerflow.application.gateways.EmailGateway;
import com.careerflow.domain.events.EmailRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** E-mails go out asynchronously and only after the originating transaction commits. */
@Component
@RequiredArgsConstructor
@Slf4j
public class EmailDispatcher {

    private final EmailGateway emailGateway;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onEmailRequested(EmailRequestedEvent event) {
        try {
            emailGateway.send(event.to(), event.subject(), event.body());
        } catch (RuntimeException e) {
            log.warn("Failed to send e-mail '{}' to {}: {}", event.subject(), event.to(), e.getMessage());
        }
    }
}
