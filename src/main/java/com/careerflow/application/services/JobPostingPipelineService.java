package com.careerflow.application.services;

import com.careerflow.application.dto.PostingCandidateResponse;
import com.careerflow.application.dto.PostingMatchResponse;
import com.careerflow.application.dto.ResumeResponse;
import com.careerflow.application.dto.StudentProfileResponse;
import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.entities.JobApplication;
import com.careerflow.domain.entities.JobPosting;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.repositories.JobApplicationRepository;
import com.careerflow.domain.repositories.ResumeRepository;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.entities.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Candidates of a posting and students matching its skills; only the posting company or admins. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobPostingPipelineService {

    private final JobPostingService jobPostingService;
    private final JobApplicationRepository jobApplicationRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ResumeRepository resumeRepository;

    public Page<PostingCandidateResponse> findCandidates(User actor, UUID postingId, ApplicationStatus status,
                                                         Pageable pageable) {
        JobPosting posting = findOwned(actor, postingId);
        // Only applications made to the current posting company (a transferred posting keeps old applicants private).
        UUID companyId = posting.getCompany().getId();
        Page<JobApplication> applications = status == null
                ? jobApplicationRepository.findByJobPostingIdAndCompanyId(postingId, companyId, pageable)
                : jobApplicationRepository.findByJobPostingIdAndCompanyIdAndApplicationStatus(
                        postingId, companyId, status, pageable);
        List<UUID> userIds = applications.getContent().stream().map(app -> app.getUser().getId()).toList();
        Map<UUID, StudentProfile> profiles = userIds.isEmpty() ? Map.of()
                : studentProfileRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));
        Map<UUID, List<ResumeResponse>> resumes = userIds.isEmpty() ? Map.of()
                : resumeRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.groupingBy(r -> r.getUser().getId(),
                        Collectors.mapping(ResumeResponse::from, Collectors.toList())));
        return applications.map(app -> {
            StudentProfile profile = profiles.get(app.getUser().getId());
            List<String> matched = profile != null ? matchedSkills(posting, profile) : List.of();
            return new PostingCandidateResponse(
                    app.getId(),
                    app.getApplicationStatus(),
                    app.getAppliedAt(),
                    app.getUser().getId(),
                    app.getUser().getName(),
                    app.getUser().getEmail(),
                    profile != null ? StudentProfileResponse.from(profile) : null,
                    matched,
                    skillMatch(posting, matched),
                    resumes.getOrDefault(app.getUser().getId(), List.of()));
        });
    }

    /**
     * Students with at least one posting skill who have not applied yet, ranked by skill match, then score.
     * Ranking happens in memory over the students sharing a skill.
     */
    public Page<PostingMatchResponse> findMatches(User actor, UUID postingId, Double minScore,
                                                  Integer minChallengesCompleted, Pageable pageable) {
        JobPosting posting = findOwned(actor, postingId);
        Set<String> skills = normalized(posting.getSkills());
        if (skills.isEmpty()) {
            return Page.empty(pageable);
        }
        Set<UUID> applicants = Set.copyOf(jobApplicationRepository.findApplicantIdsByJobPostingId(postingId));
        List<PostingMatchResponse> ranked = studentProfileRepository
                .findCandidatesForSkills(skills, minScore != null ? minScore : 0.0,
                        minChallengesCompleted != null ? minChallengesCompleted : 0)
                .stream()
                .filter(profile -> !applicants.contains(profile.getUser().getId()))
                .map(profile -> {
                    List<String> matched = matchedSkills(posting, profile);
                    return new PostingMatchResponse(StudentProfileResponse.from(profile), matched,
                            skillMatch(posting, matched));
                })
                .sorted(Comparator.comparing(PostingMatchResponse::skillMatch).reversed()
                        .thenComparing(match -> match.student().overallScore(), Comparator.reverseOrder()))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), ranked.size());
        int to = Math.min(from + pageable.getPageSize(), ranked.size());
        return new PageImpl<>(ranked.subList(from, to), pageable, ranked.size());
    }

    private JobPosting findOwned(User actor, UUID postingId) {
        JobPosting posting = jobPostingService.findEntity(postingId);
        AccessPolicy.requireAdminOr(actor, posting.getCompany().getUser().getId());
        return posting;
    }

    private static List<String> matchedSkills(JobPosting posting, StudentProfile profile) {
        Set<String> studentSkills = normalized(profile.getSkills());
        Map<String, String> matched = new LinkedHashMap<>();
        for (String skill : posting.getSkills()) {
            String key = skill.trim().toLowerCase(Locale.ROOT);
            if (studentSkills.contains(key)) {
                matched.putIfAbsent(key, skill);
            }
        }
        return List.copyOf(matched.values());
    }

    private static Double skillMatch(JobPosting posting, List<String> matched) {
        int total = normalized(posting.getSkills()).size();
        return total == 0 ? 0.0 : Math.round(1000.0 * matched.size() / total) / 10.0;
    }

    private static Set<String> normalized(List<String> skills) {
        return skills.stream().map(s -> s.trim().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }
}
