package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.Submission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

    Page<Submission> findByStudentId(UUID studentId, Pageable pageable);

    Page<Submission> findByChallengeId(UUID challengeId, Pageable pageable);

    boolean existsByStudentIdAndChallengeId(UUID studentId, UUID challengeId);

    long countByStudentId(UUID studentId);

    @Query("SELECT COUNT(DISTINCT s.challenge.id) FROM Submission s WHERE s.student.id = :studentId")
    long countDistinctChallengesByStudentId(@Param("studentId") UUID studentId);

    Page<Submission> findByStudentIdAndChallengeCompanyUserId(UUID studentId, UUID companyUserId, Pageable pageable);

    Page<Submission> findByChallengeIdAndStudentUserId(UUID challengeId, UUID studentUserId, Pageable pageable);

    List<Submission> findAllByStudentId(UUID studentId);

    @Query("SELECT s.challenge.difficulty, COUNT(s) FROM Submission s GROUP BY s.challenge.difficulty")
    List<Object[]> countGroupedByDifficulty();

    long countByStudentLinkedInstitutionId(UUID institutionId);

    @Query("SELECT s.challenge.difficulty, COUNT(s) FROM Submission s"
            + " WHERE s.student.linkedInstitution.id = :institutionId GROUP BY s.challenge.difficulty")
    List<Object[]> countGroupedByDifficultyForInstitution(@Param("institutionId") UUID institutionId);
}
