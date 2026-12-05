package com.careerflow.domain.repositories;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.entities.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {

    List<JobApplication> findByUserId(UUID userId);

    Page<JobApplication> findByUserId(UUID userId, Pageable pageable);

    Page<JobApplication> findByUserIdAndApplicationStatus(UUID userId, ApplicationStatus status, Pageable pageable);

    Page<JobApplication> findByCompanyId(UUID companyId, Pageable pageable);

    Page<JobApplication> findByCompanyIdAndApplicationStatus(UUID companyId, ApplicationStatus status,
                                                             Pageable pageable);

    Page<JobApplication> findByApplicationStatus(ApplicationStatus status, Pageable pageable);

    List<JobApplication> findByUserIdAndApplicationStatus(UUID userId, ApplicationStatus status);

    List<JobApplication> findByCompanyId(UUID companyId);

    List<JobApplication> findByCompanyIdAndApplicationStatus(UUID companyId, ApplicationStatus status);

    List<JobApplication> findByApplicationStatus(ApplicationStatus status);

    boolean existsByUserIdAndJobPostingId(UUID userId, UUID jobPostingId);

    boolean existsByUserIdAndCompanyUserId(UUID userId, UUID companyUserId);

    boolean existsByUserIdAndJobPostingIdAndIdNot(UUID userId, UUID jobPostingId, UUID id);

    @Query("SELECT ja.applicationStatus, COUNT(ja) FROM JobApplication ja GROUP BY ja.applicationStatus")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT ja.applicationStatus, COUNT(ja) FROM JobApplication ja WHERE ja.user.id IN"
            + " (SELECT sp.user.id FROM StudentProfile sp WHERE sp.linkedInstitution.id = :institutionId)"
            + " GROUP BY ja.applicationStatus")
    List<Object[]> countGroupedByStatusForInstitution(@Param("institutionId") UUID institutionId);

    String MONTHLY_SELECT = "SELECT extract(year from ja.appliedAt), extract(month from ja.appliedAt),"
            + " ja.applicationStatus, COUNT(ja) FROM JobApplication ja WHERE ja.appliedAt BETWEEN :from AND :to";
    String MONTHLY_GROUP = " GROUP BY extract(year from ja.appliedAt), extract(month from ja.appliedAt),"
            + " ja.applicationStatus ORDER BY 1, 2, 3";

    @Query(MONTHLY_SELECT + MONTHLY_GROUP)
    List<Object[]> countMonthlyByStatus(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(MONTHLY_SELECT + " AND ja.user.id IN"
            + " (SELECT sp.user.id FROM StudentProfile sp WHERE sp.linkedInstitution.id = :institutionId)"
            + MONTHLY_GROUP)
    List<Object[]> countMonthlyByStatusForInstitution(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                                      @Param("institutionId") UUID institutionId);

    @Query("SELECT COUNT(DISTINCT ja.user.id) FROM JobApplication ja WHERE ja.applicationStatus = :status"
            + " AND ja.user.id IN (SELECT sp.user.id FROM StudentProfile sp)")
    long countStudentsWithStatus(@Param("status") ApplicationStatus status);

    @Query("SELECT COUNT(DISTINCT ja.user.id) FROM JobApplication ja WHERE ja.applicationStatus = :status"
            + " AND ja.user.id IN (SELECT sp.user.id FROM StudentProfile sp WHERE sp.linkedInstitution.id = :institutionId)")
    long countStudentsWithStatusForInstitution(@Param("status") ApplicationStatus status,
                                               @Param("institutionId") UUID institutionId);

    Page<JobApplication> findByJobPostingIdAndCompanyId(UUID jobPostingId, UUID companyId, Pageable pageable);

    Page<JobApplication> findByJobPostingIdAndCompanyIdAndApplicationStatus(UUID jobPostingId, UUID companyId,
                                                                            ApplicationStatus status,
                                                                            Pageable pageable);

    @Query("SELECT ja.user.id FROM JobApplication ja WHERE ja.jobPosting.id = :jobPostingId")
    List<UUID> findApplicantIdsByJobPostingId(@Param("jobPostingId") UUID jobPostingId);

    @Modifying
    @Query("UPDATE JobApplication a SET a.notes = NULL, a.version = a.version + 1 WHERE a.user.id = :userId")
    int clearNotesByUserId(@Param("userId") UUID userId);
}
