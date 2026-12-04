package com.careerflow.application.services;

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

    @Transactional
    public StarEvaluationResponse evaluate(UUID submissionId) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));

        Challenge challenge = submission.getChallenge();

        StarEvaluationResponse aiResult = aiEvaluationGateway.evaluate(submission, challenge);

        Double finalScore = StarEvaluation.calculateFinalScore(
                aiResult.situationScore(),
                aiResult.taskScore(),
                aiResult.actionScore(),
                aiResult.resultScore()
        );

        StarEvaluation evaluation = evaluationRepository.findBySubmissionId(submissionId)
                .orElseGet(() -> StarEvaluation.builder().submission(submission).build());
        evaluation.setSituationScore(aiResult.situationScore());
        evaluation.setTaskScore(aiResult.taskScore());
        evaluation.setActionScore(aiResult.actionScore());
        evaluation.setResultScore(aiResult.resultScore());
        evaluation.setFinalScore(finalScore);
        evaluation.setFeedback(aiResult.feedback());

        evaluation = evaluationRepository.save(evaluation);
        log.info("Evaluation completed for submission: {} with score: {}", submissionId, finalScore);

        eventPublisher.publishEvent(new EvaluationCompletedEvent(
                evaluation.getId(), submissionId, submission.getStudent().getId(), finalScore));

        return new StarEvaluationResponse(
                evaluation.getId(),
                submissionId,
                evaluation.getSituationScore(),
                evaluation.getTaskScore(),
                evaluation.getActionScore(),
                evaluation.getResultScore(),
                evaluation.getFinalScore(),
                evaluation.getFeedback(),
                evaluation.getEvaluatedAt()
        );
    }

    @Transactional(readOnly = true)
    public StarEvaluationResponse findBySubmissionId(User actor, UUID submissionId) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));
        AccessPolicy.requireCanReadSubmission(actor, submission);
        StarEvaluation evaluation = evaluationRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found for submission: " + submissionId));

        return new StarEvaluationResponse(
                evaluation.getId(),
                submissionId,
                evaluation.getSituationScore(),
                evaluation.getTaskScore(),
                evaluation.getActionScore(),
                evaluation.getResultScore(),
                evaluation.getFinalScore(),
                evaluation.getFeedback(),
                evaluation.getEvaluatedAt()
        );
    }
}
