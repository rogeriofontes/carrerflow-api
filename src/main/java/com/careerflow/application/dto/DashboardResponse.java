package com.careerflow.application.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Platform-wide for admins; for institutions, student metrics only cover linked students
 * ({@code institutionId} set). {@code employabilityRate} = students with an OFFER / total students.
 */
public record DashboardResponse(
        Long totalStudents,
        Long totalCompanies,
        Long totalChallenges,
        Long totalSubmissions,
        Double averageScore,
        Map<String, Long> submissionsByDifficulty,
        List<TopStudentResponse> topStudents,
        UUID institutionId,
        Map<String, Long> applicationsByStatus,
        Long studentsWithOffer,
        Double employabilityRate
) {
}
