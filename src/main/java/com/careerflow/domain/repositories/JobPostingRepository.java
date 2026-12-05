package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.JobPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface JobPostingRepository extends JpaRepository<JobPosting, UUID> {

    Page<JobPosting> findByActiveTrue(Pageable pageable);

    Page<JobPosting> findByCompanyIdAndActiveTrue(UUID companyId, Pageable pageable);

    @Query("SELECT DISTINCT j FROM JobPosting j JOIN j.skills s WHERE s IN :skills AND j.active = true")
    Page<JobPosting> findBySkillsAndActive(@Param("skills") List<String> skills, Pageable pageable);

    @Modifying
    @Query("UPDATE JobPosting j SET j.active = false WHERE j.company.id IN "
            + "(SELECT c.id FROM Company c WHERE c.user.id = :userId)")
    int deactivateByCompanyOwner(@Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE JobPosting j SET j.active = false WHERE j.company.id = :companyId")
    int deactivateByCompanyId(@Param("companyId") UUID companyId);

    @Modifying
    @Query(value = "DELETE FROM job_posting_challenges WHERE challenge_id = :challengeId AND job_posting_id IN "
            + "(SELECT id FROM job_postings WHERE company_id <> :companyId)", nativeQuery = true)
    int unlinkChallengeFromOtherCompanies(@Param("challengeId") UUID challengeId, @Param("companyId") UUID companyId);
}
