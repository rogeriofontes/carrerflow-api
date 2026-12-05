package com.careerflow.application.services;

import com.careerflow.application.dto.StarEvaluationResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.EvaluationStatus;
import com.careerflow.domain.entities.OutboxEvent;
import com.careerflow.domain.entities.OutboxStatus;
import com.careerflow.domain.repositories.OutboxEventRepository;
import com.careerflow.domain.repositories.StarEvaluationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Transactional outbox for STAR evaluations: the event row is written in the submission's transaction, dispatched
 * right after commit and re-polled until it succeeds or reaches the attempt limit, so no evaluation is lost.
 */
@Slf4j
@Service
public class OutboxDispatcher {

    private static final int BATCH_SIZE = 20;

    /** Published after the outbox row is written, to dispatch without waiting for the next poll. */
    public record Enqueued(UUID eventId) {
    }

    private final OutboxEventRepository outboxRepository;
    private final StarEvaluationService evaluationService;
    private final StarEvaluationRepository evaluationRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate tx;
    private final int maxAttempts;
    private final long retryIntervalMs;
    private final long leaseMs;

    public OutboxDispatcher(OutboxEventRepository outboxRepository,
                            StarEvaluationService evaluationService,
                            StarEvaluationRepository evaluationRepository,
                            ApplicationEventPublisher eventPublisher,
                            PlatformTransactionManager transactionManager,
                            @Value("${careerflow.evaluation.max-attempts:5}") int maxAttempts,
                            @Value("${careerflow.evaluation.retry-interval-ms:300000}") long retryIntervalMs,
                            @Value("${careerflow.evaluation.pending-timeout-ms:600000}") long leaseMs) {
        this.outboxRepository = outboxRepository;
        this.evaluationService = evaluationService;
        this.evaluationRepository = evaluationRepository;
        this.eventPublisher = eventPublisher;
        this.tx = new TransactionTemplate(transactionManager);
        this.tx.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
        this.maxAttempts = maxAttempts;
        this.retryIntervalMs = retryIntervalMs;
        this.leaseMs = leaseMs;
    }

    /** Must run inside the caller's transaction so the event commits (or rolls back) with the business change. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueStarEvaluation(UUID submissionId) {
        enqueue(submissionId, LocalDateTime.now(), 0);
    }

    /** Always a new row: an existing one may be claimed concurrently by a worker evaluating older content. */
    private void enqueue(UUID submissionId, LocalDateTime availableAt, int attempts) {
        outboxRepository.supersede(OutboxEvent.STAR_EVALUATION, submissionId, LocalDateTime.now());
        OutboxEvent event = outboxRepository.save(OutboxEvent.builder()
                .eventType(OutboxEvent.STAR_EVALUATION)
                .aggregateId(submissionId)
                .availableAt(availableAt)
                .attempts(attempts)
                .createdAt(LocalDateTime.now())
                .build());
        eventPublisher.publishEvent(new Enqueued(event.getId()));
    }

    /** Manual (admin) evaluation; a failure is handed to the outbox so it is retried like any other. */
    @Transactional
    public StarEvaluationResponse evaluateNow(UUID submissionId) {
        StarEvaluationResponse result = evaluationService.evaluate(submissionId);
        if (result.status() != EvaluationStatus.COMPLETED) {
            // The manual call counts as the first attempt.
            enqueue(submissionId, LocalDateTime.now().plus(Duration.ofMillis(retryIntervalMs)), 1);
        }
        return result;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEnqueued(Enqueued enqueued) {
        dispatch(enqueued.eventId(), LocalDateTime.now());
    }

    @Scheduled(fixedDelayString = "${careerflow.outbox.poll-interval-ms:10000}",
            initialDelayString = "${careerflow.outbox.poll-interval-ms:10000}")
    public void poll() {
        processDue(LocalDateTime.now());
    }

    public int processDue(LocalDateTime now) {
        List<UUID> due = outboxRepository.findDue(now, PageRequest.of(0, BATCH_SIZE));
        due.forEach(id -> dispatch(id, now));
        return due.size();
    }

    private void dispatch(UUID eventId, LocalDateTime now) {
        Integer claimed = tx.execute(s -> outboxRepository.claim(eventId, now, now.plus(Duration.ofMillis(leaseMs))));
        if (claimed == null || claimed == 0) {
            return;
        }
        OutboxEvent event = outboxRepository.findById(eventId).orElseThrow();
        boolean alreadyCompleted = evaluationRepository.findBySubmissionId(event.getAggregateId())
                .map(e -> e.getEvaluationStatus() == EvaluationStatus.COMPLETED).orElse(false);
        if (alreadyCompleted) {
            // markPending runs with every enqueue, so COMPLETED means the latest content was already graded.
            complete(eventId, null);
            return;
        }
        String error = null;
        try {
            StarEvaluationResponse result = evaluationService.evaluate(event.getAggregateId());
            if (result.status() != EvaluationStatus.COMPLETED) {
                error = "Evaluation " + result.status();
            }
        } catch (ResourceNotFoundException e) {
            log.info("Outbox event {} dropped: {}", eventId, e.getMessage());
        } catch (ObjectOptimisticLockingFailureException e) {
            // Concurrent edit or grading: done only if the grade is in or a newer event owns the current content.
            boolean handledElsewhere = evaluationRepository.findBySubmissionId(event.getAggregateId())
                    .map(ev -> ev.getEvaluationStatus() == EvaluationStatus.COMPLETED).orElse(true)
                    || outboxRepository.existsByEventTypeAndAggregateIdAndStatusAndCreatedAtAfter(
                            event.getEventType(), event.getAggregateId(), OutboxStatus.PENDING, event.getCreatedAt());
            if (!handledElsewhere) {
                error = "Concurrent evaluation conflict";
            }
            log.info("Outbox event {} conflicted (handled elsewhere: {})", eventId, handledElsewhere);
        } catch (RuntimeException e) {
            log.warn("Outbox event {} failed: {}", eventId, e.getMessage());
            error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        complete(eventId, error);
    }

    private void complete(UUID eventId, String error) {
        tx.executeWithoutResult(s -> outboxRepository.findById(eventId).ifPresent(event -> {
            LocalDateTime now = LocalDateTime.now();
            event.setLockedUntil(null);
            if (error == null) {
                event.setStatus(OutboxStatus.DONE);
                event.setProcessedAt(now);
                event.setLastError(null);
            } else if (event.getAttempts() >= maxAttempts) {
                event.setStatus(OutboxStatus.FAILED);
                event.setProcessedAt(now);
                event.setLastError(truncate(error));
            } else {
                long backoff = retryIntervalMs * (1L << Math.min(event.getAttempts() - 1, 6));
                event.setAvailableAt(now.plus(Duration.ofMillis(backoff)));
                event.setLastError(truncate(error));
            }
        }));
    }

    private static String truncate(String value) {
        return value.length() > 500 ? value.substring(0, 500) : value;
    }
}
