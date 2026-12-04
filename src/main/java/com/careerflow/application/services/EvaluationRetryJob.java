package com.careerflow.application.services;

import com.careerflow.domain.entities.EvaluationStatus;
import com.careerflow.domain.repositories.StarEvaluationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Periodically retries FAILED evaluations until they succeed or reach the attempt limit. */
@Component
@RequiredArgsConstructor
@Slf4j
public class EvaluationRetryJob {

    private static final int BATCH_SIZE = 20;

    private final StarEvaluationRepository evaluationRepository;
    private final StarEvaluationService evaluationService;

    @Value("${careerflow.evaluation.max-attempts:5}")
    private int maxAttempts;

    @Scheduled(fixedDelayString = "${careerflow.evaluation.retry-interval-ms:300000}",
            initialDelayString = "${careerflow.evaluation.retry-interval-ms:300000}")
    public void retryFailedEvaluations() {
        List<UUID> submissionIds = evaluationRepository
                .findByEvaluationStatusAndAttemptsLessThan(EvaluationStatus.FAILED, maxAttempts, PageRequest.of(0, BATCH_SIZE))
                .stream()
                .map(evaluation -> evaluation.getSubmission().getId())
                .toList();
        if (submissionIds.isEmpty()) {
            return;
        }
        log.info("Retrying {} failed evaluations", submissionIds.size());
        for (UUID submissionId : submissionIds) {
            evaluationService.evaluate(submissionId);
        }
    }
}
