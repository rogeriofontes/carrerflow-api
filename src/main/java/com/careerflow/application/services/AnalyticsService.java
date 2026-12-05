package com.careerflow.application.services;

import com.careerflow.application.dto.DashboardResponse;
import com.careerflow.application.dto.TopStudentResponse;
import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.valueobjects.Difficulty;
import com.careerflow.domain.entities.Institution;
import com.careerflow.domain.valueobjects.Role;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.ChallengeRepository;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.JobApplicationRepository;
import com.careerflow.domain.repositories.StarEvaluationRepository;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.SubmissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final StudentProfileRepository studentProfileRepository;
    private final CompanyRepository companyRepository;
    private final ChallengeRepository challengeRepository;
    private final SubmissionRepository submissionRepository;
    private final StarEvaluationRepository evaluationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InstitutionService institutionService;

    /** Institutions only see their linked students; admins see the whole platform. */
    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(User actor) {
        UUID institutionId = null;
        if (actor.getRole() == Role.INSTITUTION) {
            Institution institution = institutionService.requireByUser(actor.getId());
            institutionId = institution.getId();
        }
        Pageable top10 = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "overallScore"));
        boolean scoped = institutionId != null;

        long totalStudents = scoped
                ? studentProfileRepository.countByLinkedInstitutionId(institutionId)
                : studentProfileRepository.count();
        long totalSubmissions = scoped
                ? submissionRepository.countByStudentLinkedInstitutionId(institutionId)
                : submissionRepository.count();
        Double averageScore = (scoped
                ? evaluationRepository.findAverageCompletedScoreForInstitution(institutionId)
                : evaluationRepository.findAverageCompletedScore()).orElse(0.0);

        Map<String, Long> submissionsByDifficulty = new LinkedHashMap<>();
        for (Difficulty difficulty : Difficulty.values()) {
            submissionsByDifficulty.put(difficulty.name(), 0L);
        }
        for (Object[] row : scoped
                ? submissionRepository.countGroupedByDifficultyForInstitution(institutionId)
                : submissionRepository.countGroupedByDifficulty()) {
            submissionsByDifficulty.put(((Difficulty) row[0]).name(), (Long) row[1]);
        }

        Map<String, Long> applicationsByStatus = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            applicationsByStatus.put(status.name(), 0L);
        }
        for (Object[] row : scoped
                ? jobApplicationRepository.countGroupedByStatusForInstitution(institutionId)
                : jobApplicationRepository.countGroupedByStatus()) {
            applicationsByStatus.put(((ApplicationStatus) row[0]).name(), (Long) row[1]);
        }
        long studentsWithOffer = scoped
                ? jobApplicationRepository.countStudentsWithStatusForInstitution(ApplicationStatus.OFFER, institutionId)
                : jobApplicationRepository.countStudentsWithStatus(ApplicationStatus.OFFER);

        List<TopStudentResponse> topStudents = (scoped
                ? studentProfileRepository.findByLinkedInstitutionId(institutionId, top10)
                : studentProfileRepository.findAll(top10))
                .getContent()
                .stream()
                .map(this::toTopStudent)
                .toList();

        return new DashboardResponse(
                totalStudents,
                companyRepository.count(),
                challengeRepository.count(),
                totalSubmissions,
                round(averageScore),
                submissionsByDifficulty,
                topStudents,
                institutionId,
                applicationsByStatus,
                studentsWithOffer,
                totalStudents == 0 ? 0.0 : round(100.0 * studentsWithOffer / totalStudents)
        );
    }

    /**
     * CSV ({@code month,status,applications}) of applications per month and status, aggregated in the database.
     * Defaults to the last 12 months; institutions only see their linked students.
     */
    @Transactional(readOnly = true)
    public String exportApplicationsCsv(User actor, LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusMonths(12).withDayOfMonth(1);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        List<Object[]> rows = actor.getRole() == Role.INSTITUTION
                ? jobApplicationRepository.countMonthlyByStatusForInstitution(start, end,
                        institutionService.requireByUser(actor.getId()).getId())
                : jobApplicationRepository.countMonthlyByStatus(start, end);
        StringBuilder csv = new StringBuilder("month,status,applications\n");
        for (Object[] row : rows) {
            csv.append(String.format("%04d-%02d,%s,%d", ((Number) row[0]).intValue(), ((Number) row[1]).intValue(),
                    ((ApplicationStatus) row[2]).name(), ((Number) row[3]).longValue())).append('\n');
        }
        return csv.toString();
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private TopStudentResponse toTopStudent(StudentProfile profile) {
        return new TopStudentResponse(
                profile.getId(),
                profile.getUser().getName(),
                profile.getOverallScore(),
                profile.getChallengesCompleted(),
                profile.getSkills()
        );
    }
}
