package com.careerflow.application.services;

import com.careerflow.infrastructure.observability.BusinessMetrics;
import com.careerflow.domain.entities.NotificationType;
import com.careerflow.domain.entities.EvaluationStatus;
import com.careerflow.domain.entities.User;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.application.dto.StarEvaluationResponse;
import com.careerflow.application.gateways.AiEvaluationGateway;
import com.careerflow.domain.entities.Challenge;
import com.careerflow.domain.entities.StarEvaluation;
import com.careerflow.domain.entities.Submission;
import com.careerflow.domain.events.EvaluationCompletedEvent;
import com.careerflow.domain.events.SubmissionCreatedEvent;
import com.careerflow.domain.repositories.StarEvaluationRepository;
import com.careerflow.domain.repositories.SubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StarEvaluationService {

    private final StarEvaluationRepository evaluationRepository;
    private final SubmissionRepository submissionRepository;
    private final AiEvaluationGateway aiEvaluationGateway;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationService notificationService;
    private final BusinessMetrics businessMetrics;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handleSubmissionCreated(SubmissionCreatedEvent event) {
        log.info("Processing evaluation for submission: {}", event.submissionId());
        try {
            evaluate(event.submissionId());
        } catch (Exception e) {
            log.error("Failed to evaluate submission: {}", event.submissionId(), e);
        }
    }

    /** Calls the AI; on failure the evaluation is kept as FAILED (no score) for {@link EvaluationRetryJob}. */
    @Transactional
    public StarEvaluationResponse evaluate(UUID submissionId) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));

        StarEvaluation evaluation = evaluationRepository.findBySubmissionId(submissionId)
                .orElseGet(() -> StarEvaluation.builder().submission(submission).build());
        evaluation.setAttempts(evaluation.getAttempts() + 1);

        StarEvaluationResponse aiResult;
        try {
            aiResult = businessMetrics.timeAiEvaluation(
                    () -> aiEvaluationGateway.evaluate(submission, submission.getChallenge()));
        } catch (RuntimeException e) {
            log.warn("Evaluation failed for submission {} (attempt {}): {}",
                    submissionId, evaluation.getAttempts(), e.getMessage());
            evaluation.setEvaluationStatus(EvaluationStatus.FAILED);
            evaluation.setSituationScore(null);
            evaluation.setTaskScore(null);
            evaluation.setActionScore(null);
            evaluation.setResultScore(null);
            evaluation.setFinalScore(null);
            evaluation.setFeedback(null);
            evaluation = evaluationRepository.save(evaluation);
            businessMetrics.evaluationFinished(EvaluationStatus.FAILED);
            eventPublisher.publishEvent(new EvaluationCompletedEvent(
                    evaluation.getId(), submissionId, submission.getStudent().getId(), null));
            return StarEvaluationResponse.from(evaluation);
        }

        Double finalScore = StarEvaluation.calculateFinalScore(
                aiResult.situationScore(),
                aiResult.taskScore(),
                aiResult.actionScore(),
                aiResult.resultScore()
        );
        evaluation.setEvaluationStatus(EvaluationStatus.COMPLETED);
        evaluation.setSituationScore(aiResult.situationScore());
        evaluation.setTaskScore(aiResult.taskScore());
        evaluation.setActionScore(aiResult.actionScore());
        evaluation.setResultScore(aiResult.resultScore());
        evaluation.setFinalScore(finalScore);
        evaluation.setFeedback(aiResult.feedback());

        evaluation = evaluationRepository.save(evaluation);
        businessMetrics.evaluationFinished(EvaluationStatus.COMPLETED);
        log.info("Evaluation completed for submission: {} with score: {}", submissionId, finalScore);
        notificationService.notify(submission.getStudent().getUser(), NotificationType.EVALUATION_COMPLETED,
                "Avaliação STAR concluída: " + submission.getChallenge().getTitle(),
                "Sua submissão recebeu nota " + finalScore + ".");

        eventPublisher.publishEvent(new EvaluationCompletedEvent(
                evaluation.getId(), submissionId, submission.getStudent().getId(), finalScore));

        return StarEvaluationResponse.from(evaluation);
    }

    /** Marks the evaluation as PENDING (new or edited submission) until the async evaluation runs. */
    @Transactional
    public void markPending(Submission submission) {
        StarEvaluation evaluation = evaluationRepository.findBySubmissionId(submission.getId())
                .orElseGet(() -> StarEvaluation.builder().submission(submission).build());
        evaluation.setEvaluationStatus(EvaluationStatus.PENDING);
        evaluation.setAttempts(0);
        evaluationRepository.save(evaluation);
    }

    @Transactional(readOnly = true)
    public StarEvaluationResponse findBySubmissionId(User actor, UUID submissionId) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));
        AccessPolicy.requireCanReadSubmission(actor, submission);
        StarEvaluation evaluation = evaluationRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found for submission: " + submissionId));

        return StarEvaluationResponse.from(evaluation);
    }
}
