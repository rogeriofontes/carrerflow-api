package com.careerflow.application.dto;

import com.careerflow.domain.entities.EvaluationStatus;
import com.careerflow.domain.entities.StarEvaluation;

import java.time.LocalDateTime;
import java.util.UUID;

/** Scores and feedback are null unless {@code status} is COMPLETED. */
public record StarEvaluationResponse(
        UUID id,
        UUID submissionId,
        Double situationScore,
        Double taskScore,
        Double actionScore,
        Double resultScore,
        Double finalScore,
        String feedback,
        LocalDateTime evaluatedAt,
        EvaluationStatus status,
        int attempts
) {

    /** Result produced by the AI gateway, before it is persisted. */
    public StarEvaluationResponse(UUID id, UUID submissionId, Double situationScore, Double taskScore,
                                  Double actionScore, Double resultScore, Double finalScore,
                                  String feedback, LocalDateTime evaluatedAt) {
        this(id, submissionId, situationScore, taskScore, actionScore, resultScore, finalScore,
                feedback, evaluatedAt, EvaluationStatus.COMPLETED, 0);
    }

    public static StarEvaluationResponse from(StarEvaluation evaluation) {
        return new StarEvaluationResponse(
                evaluation.getId(),
                evaluation.getSubmission().getId(),
                evaluation.getSituationScore(),
                evaluation.getTaskScore(),
                evaluation.getActionScore(),
                evaluation.getResultScore(),
                evaluation.getFinalScore(),
                evaluation.getFeedback(),
                evaluation.getEvaluatedAt(),
                evaluation.getEvaluationStatus(),
                evaluation.getAttempts()
        );
    }
}
