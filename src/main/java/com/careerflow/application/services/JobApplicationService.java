package com.careerflow.application.services;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.domain.entities.NotificationType;
import com.careerflow.application.dto.JobApplicationRequest;
import com.careerflow.application.dto.JobApplicationResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.JobApplication;
import com.careerflow.domain.entities.JobPosting;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.InterviewRepository;
import com.careerflow.domain.repositories.JobApplicationRepository;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class JobApplicationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final InterviewRepository interviewRepository;
    private final JobPostingService jobPostingService;
    private final NotificationService notificationService;

    public JobApplicationResponse create(User actor, JobApplicationRequest request) {
        User applicant = findUser(AccessPolicy.resolveTargetUser(actor, request.userId()));
        JobApplication application = JobApplication.builder()
                .user(applicant)
                .applicationStatus(ApplicationStatus.APPLIED)
                .appliedAt(request.appliedAt() != null ? request.appliedAt() : LocalDate.now())
                .notes(request.notes())
                .build();
        applyTarget(application, request);
        validatePosting(application);

        JobApplication saved = jobApplicationRepository.save(application);
        for (User member : saved.getCompany().members()) {
            notificationService.notify(member, NotificationType.APPLICATION_RECEIVED,
                    "Nova candidatura: " + saved.getPosition(),
                    applicant.getName() + " se candidatou para " + saved.getPosition() + ".", applicant.getId());
        }
        return JobApplicationResponse.from(saved);
    }

    /** Applicant (or admin) edits their own data; the status only changes through {@link #changeStatus}. */
    public JobApplicationResponse update(User actor, UUID id, JobApplicationRequest request) {
        JobApplication application = findEntity(id);
        AccessPolicy.requireAdminOr(actor, application.getUser().getId());
        boolean userChanged = request.userId() != null && !request.userId().equals(application.getUser().getId());
        if (userChanged) {
            AccessPolicy.requireAdminOr(actor);
            application.setUser(findUser(request.userId()));
        }
        UUID previousCompanyId = application.getCompany().getId();
        UUID previousPostingId = postingId(application);
        String previousPosition = application.getPosition();
        applyTarget(application, request);
        boolean targetChanged = !previousCompanyId.equals(application.getCompany().getId())
                || !Objects.equals(previousPostingId, postingId(application))
                || !previousPosition.equals(application.getPosition());
        if (targetChanged) {
            if (application.getApplicationStatus() != ApplicationStatus.APPLIED) {
                throw new IllegalArgumentException("The target of an application can only change while it is APPLIED");
            }
        }
        if (targetChanged || userChanged) {
            validatePosting(application);
        }
        if (request.appliedAt() != null) {
            application.setAppliedAt(request.appliedAt());
        }
        application.setNotes(request.notes());
        return JobApplicationResponse.from(application);
    }

    /** The company advances or rejects; the applicant may only withdraw. */
    public JobApplicationResponse changeStatus(User actor, UUID id, ApplicationStatus next) {
        JobApplication application = findAccessible(actor, id);
        ApplicationStatus current = application.getApplicationStatus();
        boolean admin = AccessPolicy.isAdmin(actor);
        if (next == ApplicationStatus.WITHDRAWN) {
            if (!admin && !actor.getId().equals(application.getUser().getId())) {
                throw new SecurityException("Only the applicant can withdraw an application");
            }
            if (!current.applicantCanMoveTo(next)) {
                throw new IllegalArgumentException("Invalid status transition: " + current + " -> " + next);
            }
        } else {
            if (!admin && !AccessPolicy.isCompanyMember(actor, application.getCompany())) {
                throw new SecurityException("Only the company can change the application status");
            }
            if (!current.companyCanMoveTo(next)) {
                throw new IllegalArgumentException("Invalid status transition: " + current + " -> " + next);
            }
        }
        application.setApplicationStatus(next);
        List<User> recipients = next == ApplicationStatus.WITHDRAWN
                ? application.getCompany().members()
                : List.of(application.getUser());
        for (User recipient : recipients) {
            if (!recipient.getId().equals(actor.getId())) {
                notificationService.notify(recipient, NotificationType.APPLICATION_STATUS_CHANGED,
                        "Candidatura atualizada: " + application.getPosition(),
                        "A candidatura de " + application.getUser().getName() + " para " + application.getPosition()
                                + " mudou de " + current + " para " + next + ".", application.getUser().getId());
            }
        }
        return JobApplicationResponse.from(application);
    }

    @Transactional(readOnly = true)
    public JobApplicationResponse findById(User actor, UUID id) {
        return JobApplicationResponse.from(findAccessible(actor, id));
    }

    @Transactional(readOnly = true)
    public Page<JobApplicationResponse> findAll(User actor, UUID userId, ApplicationStatus status, Pageable pageable) {
        Page<JobApplication> result;
        if (actor.getRole() == Role.COMPANY && userId == null) {
            UUID companyId = companyRepository.findByMemberUserId(actor.getId()).map(Company::getId).orElse(null);
            if (companyId == null) {
                return Page.empty(pageable);
            }
            result = status != null
                    ? jobApplicationRepository.findByCompanyIdAndApplicationStatus(companyId, status, pageable)
                    : jobApplicationRepository.findByCompanyId(companyId, pageable);
        } else {
            UUID effectiveUserId = AccessPolicy.isAdmin(actor) ? userId : AccessPolicy.resolveTargetUser(actor, userId);
            if (effectiveUserId != null) {
                result = status != null
                        ? jobApplicationRepository.findByUserIdAndApplicationStatus(effectiveUserId, status, pageable)
                        : jobApplicationRepository.findByUserId(effectiveUserId, pageable);
            } else {
                result = status != null
                        ? jobApplicationRepository.findByApplicationStatus(status, pageable)
                        : jobApplicationRepository.findAll(pageable);
            }
        }
        return result.map(JobApplicationResponse::from);
    }

    public void delete(User actor, UUID id) {
        JobApplication application = findEntity(id);
        AccessPolicy.requireAdminOr(actor, application.getUser().getId());
        interviewRepository.deleteAll(interviewRepository.findByJobApplicationId(id));
        jobApplicationRepository.delete(application);
    }

    /** Admin or the user that owns the target company. */
    JobApplication findManageable(User actor, UUID id) {
        JobApplication application = findEntity(id);
        AccessPolicy.requireAdminOrCompanyMember(actor, application.getCompany());
        return application;
    }

    /** Admin, the applicant, or the user that owns the target company. */
    JobApplication findAccessible(User actor, UUID id) {
        JobApplication application = findEntity(id);
        if (!AccessPolicy.isCompanyMember(actor, application.getCompany())) {
            AccessPolicy.requireAdminOr(actor, application.getUser().getId());
        }
        return application;
    }

    private JobApplication findEntity(UUID id) {
        return jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found: " + id));
    }

    /** A job posting defines company and position; otherwise both must be given explicitly. */
    private void applyTarget(JobApplication application, JobApplicationRequest request) {
        if (request.jobPostingId() != null) {
            JobPosting posting = jobPostingService.findEntity(request.jobPostingId());
            boolean samePosting = posting.getId().equals(postingId(application));
            application.setJobPosting(posting);
            application.setCompany(posting.getCompany());
            if (StringUtils.hasText(request.position())) {
                application.setPosition(request.position());
            } else if (!samePosting) {
                application.setPosition(posting.getTitle());
            }
            return;
        }
        if (request.companyId() == null || !StringUtils.hasText(request.position())) {
            throw new IllegalArgumentException("Provide jobPostingId, or companyId and position");
        }
        application.setJobPosting(null);
        application.setCompany(findCompany(request.companyId()));
        application.setPosition(request.position());
    }

    private void validatePosting(JobApplication application) {
        JobPosting posting = application.getJobPosting();
        if (posting == null) {
            return;
        }
        if (!posting.isActive()) {
            throw new IllegalArgumentException("Job posting is no longer active: " + posting.getId());
        }
        boolean duplicate = application.getId() == null
                ? jobApplicationRepository.existsByUserIdAndJobPostingId(application.getUser().getId(), posting.getId())
                : jobApplicationRepository.existsByUserIdAndJobPostingIdAndIdNot(
                        application.getUser().getId(), posting.getId(), application.getId());
        if (duplicate) {
            throw new IllegalArgumentException("User already applied to this job posting");
        }
    }

    private static UUID postingId(JobApplication application) {
        return application.getJobPosting() != null ? application.getJobPosting().getId() : null;
    }

    private User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private Company findCompany(UUID id) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + id));
        if (!company.isActive()) {
            throw new IllegalArgumentException("Company is inactive: " + id);
        }
        return company;
    }
}
