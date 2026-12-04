package com.careerflow.domain.repositories;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.domain.entities.Interview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InterviewRepository extends JpaRepository<Interview, UUID> {

    List<Interview> findByJobApplicationId(UUID jobApplicationId);

    List<Interview> findByJobApplicationUserId(UUID userId);

    List<Interview> findByJobApplicationCompanyId(UUID companyId);

    Page<Interview> findByJobApplicationId(UUID jobApplicationId, Pageable pageable);

    Page<Interview> findByJobApplicationUserId(UUID userId, Pageable pageable);

    Page<Interview> findByJobApplicationCompanyId(UUID companyId, Pageable pageable);
}
