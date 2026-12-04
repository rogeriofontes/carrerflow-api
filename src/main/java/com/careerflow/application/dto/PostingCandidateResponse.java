package com.careerflow.application.dto;

import com.careerflow.domain.entities.ApplicationStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** An application to a job posting, with what the company needs to screen the candidate. */
public record PostingCandidateResponse(
        UUID applicationId,
        ApplicationStatus status,
        LocalDate appliedAt,
        UUID userId,
        String name,
        String email,
        StudentProfileResponse profile,
        List<String> matchedSkills,
        Double skillMatch,
        List<ResumeResponse> resumes
) {
}
