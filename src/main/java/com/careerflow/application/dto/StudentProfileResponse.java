package com.careerflow.application.dto;

import com.careerflow.domain.entities.StudentProfile;

import java.util.List;
import java.util.UUID;

public record StudentProfileResponse(
        UUID id,
        UUID userId,
        String name,
        String course,
        String institution,
        List<String> skills,
        Double overallScore,
        Integer challengesCompleted,
        UUID institutionId
) {

    public static StudentProfileResponse from(StudentProfile profile) {
        return new StudentProfileResponse(
                profile.getId(),
                profile.getUser().getId(),
                profile.getUser().getName(),
                profile.getCourse(),
                profile.getInstitution(),
                profile.getSkills(),
                profile.getOverallScore(),
                profile.getChallengesCompleted(),
                profile.getLinkedInstitution() != null ? profile.getLinkedInstitution().getId() : null
        );
    }
}
