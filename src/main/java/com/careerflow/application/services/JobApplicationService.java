package com.careerflow.application.services;

import com.careerflow.application.dto.JobApplicationRequest;
import com.careerflow.application.dto.JobApplicationResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.JobApplication;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.InterviewRepository;
import com.careerflow.domain.repositories.JobApplicationRepository;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class JobApplicationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final InterviewRepository interviewRepository;

    public JobApplicationResponse create(User actor, JobApplicationRequest request) {
        JobApplication application = JobApplication.builder()
                .user(findUser(AccessPolicy.resolveTargetUser(actor, request.userId())))
                .company(findCompany(request.companyId()))
                .position(request.position())
                .applicationStatus(request.status())
                .appliedAt(request.appliedAt())
                .notes(request.notes())
                .build();

        return JobApplicationResponse.from(jobApplicationRepository.save(application));
    }

    public JobApplicationResponse update(User actor, UUID id, JobApplicationRequest request) {
        JobApplication application = findAccessible(actor, id);
        if (request.userId() != null && !request.userId().equals(application.getUser().getId())) {
            AccessPolicy.requireAdminOr(actor);
            application.setUser(findUser(request.userId()));
        }
        application.setCompany(findCompany(request.companyId()));
        application.setPosition(request.position());
        application.setApplicationStatus(request.status());
        application.setAppliedAt(request.appliedAt());
        application.setNotes(request.notes());
        return JobApplicationResponse.from(application);
    }

    @Transactional(readOnly = true)
    public JobApplicationResponse findById(User actor, UUID id) {
        return JobApplicationResponse.from(findAccessible(actor, id));
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> findAll(User actor, UUID userId, ApplicationStatus status) {
        List<JobApplication> result;
        if (actor.getRole() == Role.COMPANY && userId == null) {
            UUID companyId = companyRepository.findByUserId(actor.getId()).map(Company::getId).orElse(null);
            if (companyId == null) {
                return List.of();
            }
            result = status != null
                    ? jobApplicationRepository.findByCompanyIdAndApplicationStatus(companyId, status)
                    : jobApplicationRepository.findByCompanyId(companyId);
        } else {
            UUID effectiveUserId = AccessPolicy.isAdmin(actor) ? userId : AccessPolicy.resolveTargetUser(actor, userId);
            if (effectiveUserId != null) {
                result = status != null
                        ? jobApplicationRepository.findByUserIdAndApplicationStatus(effectiveUserId, status)
                        : jobApplicationRepository.findByUserId(effectiveUserId);
            } else {
                result = status != null
                        ? jobApplicationRepository.findByApplicationStatus(status)
                        : jobApplicationRepository.findAll();
            }
        }
        return result.stream().map(JobApplicationResponse::from).toList();
    }

    public void delete(User actor, UUID id) {
        JobApplication application = findEntity(id);
        AccessPolicy.requireAdminOr(actor, application.getUser().getId());
        interviewRepository.deleteAll(interviewRepository.findByJobApplicationId(id));
        jobApplicationRepository.delete(application);
    }

    /** Admin, the applicant, or the user that owns the target company. */
    JobApplication findAccessible(User actor, UUID id) {
        JobApplication application = findEntity(id);
        AccessPolicy.requireAdminOr(actor,
                application.getUser().getId(),
                application.getCompany().getUser().getId());
        return application;
    }

    private JobApplication findEntity(UUID id) {
        return jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found: " + id));
    }

    private User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private Company findCompany(UUID id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + id));
    }
}
