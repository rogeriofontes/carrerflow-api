package com.careerflow.domain.repositories;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import com.careerflow.domain.entities.EvaluationStatus;
import com.careerflow.domain.entities.StarEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface StarEvaluationRepository extends JpaRepository<StarEvaluation, UUID> {

    Optional<StarEvaluation> findBySubmissionId(UUID submissionId);

    /** FAILED evaluations, plus PENDING ones whose async evaluation was lost (e.g. restart). */
    @Query("SELECT se FROM StarEvaluation se JOIN FETCH se.submission"
            + " WHERE se.attempts < :maxAttempts"
            + " AND (se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.FAILED"
            + " OR (se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.PENDING"
            + " AND se.lastModifiedDate < :stalePendingBefore))"
            + " ORDER BY se.lastModifiedDate")
    List<StarEvaluation> findRetryable(@Param("maxAttempts") int maxAttempts,
                                       @Param("stalePendingBefore") LocalDateTime stalePendingBefore,
                                       Pageable pageable);

    @Query("SELECT AVG(se.finalScore) FROM StarEvaluation se"
            + " WHERE se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.COMPLETED")
    Optional<Double> findAverageCompletedScore();

    @Query("SELECT AVG(se.finalScore) FROM StarEvaluation se"
            + " WHERE se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.COMPLETED"
            + " AND se.submission.student.linkedInstitution.id = :institutionId")
    Optional<Double> findAverageCompletedScoreForInstitution(@Param("institutionId") UUID institutionId);

    @Query("SELECT AVG(se.finalScore) FROM StarEvaluation se WHERE se.submission.student.id = :studentId"
            + " AND se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.COMPLETED")
    Optional<Double> findAverageScoreByStudentId(@Param("studentId") UUID studentId);

    long countByEvaluationStatus(EvaluationStatus evaluationStatus);
}
