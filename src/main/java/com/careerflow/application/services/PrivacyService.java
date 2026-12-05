package com.careerflow.application.services;

import com.careerflow.application.dto.ConsentResponse;
import com.careerflow.application.dto.InterviewResponse;
import com.careerflow.application.dto.JobApplicationResponse;
import com.careerflow.application.dto.NotificationResponse;
import com.careerflow.application.dto.ResumeResponse;
import com.careerflow.application.dto.StarEvaluationResponse;
import com.careerflow.application.dto.StudentProfileResponse;
import com.careerflow.domain.entities.Submission;
import com.careerflow.domain.entities.User;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.InstitutionRepository;
import com.careerflow.domain.repositories.InterviewRepository;
import com.careerflow.domain.repositories.JobApplicationRepository;
import com.careerflow.domain.repositories.JobPostingRepository;
import com.careerflow.domain.repositories.NotificationRepository;
import com.careerflow.domain.repositories.PasswordResetTokenRepository;
import com.careerflow.domain.repositories.ResumeRepository;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.SubmissionRepository;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** LGPD rights of the data subject: consent record, data portability (export) and erasure (anonymization). */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrivacyService {

    static final String DELETED_NAME = "Usuário removido";
    static final String DELETED_AUDITOR = "deleted-user";
    private static final List<String> AUDITED_TABLES = List.of("users", "student_profiles", "companies",
            "institutions", "challenges", "submissions", "star_evaluations", "job_postings", "job_applications",
            "interviews", "resumes", "notifications", "password_reset_tokens");

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final StudentProfileService studentProfileService;
    private final CompanyRepository companyRepository;
    private final InstitutionRepository institutionRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeService resumeService;
    private final SubmissionRepository submissionRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final NotificationRepository notificationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    @Value("${careerflow.legal.terms-version:1.0}")
    private String termsVersion;

    @Transactional(readOnly = true)
    public ConsentResponse getConsent(UUID userId) {
        return toConsent(load(userId));
    }

    @Transactional
    public ConsentResponse acceptCurrentTerms(UUID userId) {
        User user = load(userId);
        user.acceptTerms(termsVersion);
        return toConsent(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> export(UUID userId) {
        User user = load(userId);
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("id", user.getId());
        account.put("name", user.getName());
        account.put("email", user.getEmail());
        account.put("role", user.getRole());
        account.put("active", user.isActive());
        account.put("createdAt", user.getCreatedDate());
        account.put("consent", toConsent(user));
        data.put("exportedAt", LocalDateTime.now());
        data.put("account", account);

        studentProfileRepository.findByUserId(userId).ifPresent(profile -> {
            data.put("studentProfile", StudentProfileResponse.from(profile));
            data.put("submissions", submissionRepository.findAllByStudentId(profile.getId()).stream()
                    .map(PrivacyService::submission).toList());
        });
        companyRepository.findByUserId(userId).ifPresent(company -> data.put("company", map(
                "id", company.getId(), "name", company.getName(), "segment", company.getSegment(),
                "description", company.getDescription(), "website", company.getWebsite())));
        institutionRepository.findByUserId(userId).ifPresent(institution -> data.put("institution", map(
                "id", institution.getId(), "name", institution.getName(),
                "description", institution.getDescription(), "website", institution.getWebsite())));
        data.put("resumes", resumeRepository.findByUserId(userId).stream().map(ResumeResponse::from).toList());
        data.put("jobApplications", jobApplicationRepository.findByUserId(userId).stream()
                .map(JobApplicationResponse::from).toList());
        data.put("interviews", interviewRepository.findByJobApplicationUserId(userId).stream()
                .map(InterviewResponse::from).toList());
        data.put("notifications", notificationRepository.findByUserId(userId, Pageable.unpaged()).stream()
                .map(NotificationResponse::from).toList());
        return data;
    }

    /** Holder's own request: requires the current password. */
    @Transactional
    public void deleteOwnAccount(UUID userId, String currentPassword) {
        User user = load(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        anonymize(userId);
    }

    /**
     * Erases personal data and keeps only what other parties legitimately need: applications stay (without notes)
     * so company pipelines and institution indicators remain consistent, but point to an anonymous account.
     * Company and institution records are legal entities and are kept.
     */
    @Transactional
    public void anonymize(UUID userId) {
        userRepository.lockById(userId);
        User user = load(userId);
        if (user.getDeletedAt() != null) {
            return;
        }
        if (user.getRole() == Role.ADMIN && user.isActive()
                && userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("Cannot delete the last active admin");
        }
        studentProfileRepository.findByUserId(userId)
                .ifPresent(profile -> studentProfileService.deleteById(profile.getId()));
        var resumes = resumeRepository.findByUserId(userId);
        resumeRepository.deleteAll(resumes);
        resumes.forEach(resume -> resumeService.deleteFileAfterCommit(resume.getFileKey()));
        jobApplicationRepository.clearNotesByUserId(userId);
        jobPostingRepository.deactivateByCompanyOwner(userId);
        notificationRepository.deleteByUserId(userId);
        notificationRepository.redactApplicantName(userId, user.getName() + " se candidatou",
                DELETED_NAME + " se candidatou", "A candidatura de " + user.getName() + " para ",
                "A candidatura de " + DELETED_NAME + " para ");
        passwordResetTokenRepository.deleteByUserId(userId);

        String oldEmail = user.getEmail();
        user.setName(DELETED_NAME);
        user.setEmail("deleted-" + UUID.randomUUID() + "@deleted.invalid");
        user.changePassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setActive(false);
        user.setDeletedAt(LocalDateTime.now());
        userRepository.saveAndFlush(user);
        for (String table : AUDITED_TABLES) {
            jdbcTemplate.update("UPDATE " + table + " SET create_by = ? WHERE create_by = ?", DELETED_AUDITOR, oldEmail);
            jdbcTemplate.update("UPDATE " + table + " SET last_modified_by = ? WHERE last_modified_by = ?",
                    DELETED_AUDITOR, oldEmail);
        }
        log.info("User {} anonymized (LGPD erasure)", userId);
    }

    private User load(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private ConsentResponse toConsent(User user) {
        return new ConsentResponse(user.getTermsAcceptedVersion(), user.getTermsAcceptedAt(), termsVersion,
                Objects.equals(user.getTermsAcceptedVersion(), termsVersion));
    }

    private static Map<String, Object> submission(Submission s) {
        Map<String, Object> m = map("id", s.getId(), "challengeId", s.getChallenge().getId(),
                "challengeTitle", s.getChallenge().getTitle(), "situation", s.getSituation(), "task", s.getTask(),
                "action", s.getAction(), "result", s.getResult(), "githubUrl", s.getGithubUrl());
        m.put("submittedAt", s.getSubmittedAt());
        m.put("evaluation", s.getEvaluation() == null ? null : StarEvaluationResponse.from(s.getEvaluation()));
        return m;
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }
}
