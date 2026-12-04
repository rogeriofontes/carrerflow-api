package com.careerflow.domain.repositories;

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

    @Query("SELECT se FROM StarEvaluation se JOIN FETCH se.submission"
            + " WHERE se.evaluationStatus = :status AND se.attempts < :maxAttempts ORDER BY se.lastModifiedDate")
    List<StarEvaluation> findByEvaluationStatusAndAttemptsLessThan(@Param("status") EvaluationStatus status,
                                                                  @Param("maxAttempts") int maxAttempts,
                                                                  Pageable pageable);

    @Query("SELECT AVG(se.finalScore) FROM StarEvaluation se"
            + " WHERE se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.COMPLETED")
    Optional<Double> findAverageCompletedScore();

    @Query("SELECT AVG(se.finalScore) FROM StarEvaluation se WHERE se.submission.student.id = :studentId"
            + " AND se.evaluationStatus = com.careerflow.domain.entities.EvaluationStatus.COMPLETED")
    Optional<Double> findAverageScoreByStudentId(@Param("studentId") UUID studentId);
}
