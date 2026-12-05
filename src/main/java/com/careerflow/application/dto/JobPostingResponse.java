package com.careerflow.application.dto;

import com.careerflow.domain.entities.Challenge;
import com.careerflow.domain.entities.EmploymentType;
import com.careerflow.domain.entities.JobPosting;
import com.careerflow.domain.entities.WorkMode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record JobPostingResponse(
        UUID id,
        UUID companyId,
        String companyName,
        String title,
        String description,
        String location,
        WorkMode workMode,
        EmploymentType employmentType,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        List<String> skills,
        boolean active,
        LocalDateTime createdAt,
        List<UUID> challengeIds
) {

    public static JobPostingResponse from(JobPosting posting) {
        return new JobPostingResponse(
                posting.getId(),
                posting.getCompany().getId(),
                posting.getCompany().getName(),
                posting.getTitle(),
                posting.getDescription(),
                posting.getLocation(),
                posting.getWorkMode(),
                posting.getEmploymentType(),
                posting.getSalaryMin(),
                posting.getSalaryMax(),
                List.copyOf(posting.getSkills()),
                posting.isActive(),
                posting.getCreatedDate(),
                posting.getChallenges().stream().map(Challenge::getId).toList()
        );
    }
}
