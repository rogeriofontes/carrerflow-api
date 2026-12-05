package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.Company;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Optional<Company> findByUserId(UUID userId);
    Page<Company> findAllByUserId(UUID userId, Pageable pageable);

    /** Company where the user is the owner or a recruiter. */
    @Query("SELECT DISTINCT c FROM Company c LEFT JOIN c.recruiters r WHERE c.user.id = :userId OR r.id = :userId")
    Optional<Company> findByMemberUserId(@Param("userId") UUID userId);

    Page<Company> findByActiveTrue(Pageable pageable);

    boolean existsByCnpj(String cnpj);

    boolean existsByCnpjAndIdNot(String cnpj, UUID id);

    @Modifying
    @Query(value = "DELETE FROM company_recruiters WHERE user_id = :userId", nativeQuery = true)
    int removeRecruiterMemberships(@Param("userId") UUID userId);
}
