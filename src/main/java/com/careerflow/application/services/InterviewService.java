package com.careerflow.application.services;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.domain.entities.NotificationType;
import com.careerflow.domain.entities.JobApplication;
import com.careerflow.domain.entities.InterviewResult;
import com.careerflow.application.dto.InterviewRequest;
import com.careerflow.application.dto.InterviewResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.Interview;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.InterviewRepository;
import com.careerflow.domain.valueobjects.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final JobApplicationService jobApplicationService;
    private final CompanyRepository companyRepository;
    private final NotificationService notificationService;

    /** Only the company that owns the application (or an admin) manages interviews; they start PENDING. */
    public InterviewResponse create(User actor, InterviewRequest request) {
        JobApplication application = jobApplicationService.findManageable(actor, request.jobApplicationId());
        if (application.getApplicationStatus().isClosed()) {
            throw new IllegalArgumentException("Cannot schedule an interview for a closed application");
        }
        Interview interview = Interview.builder()
                .jobApplication(application)
                .scheduledAt(request.scheduledAt())
                .type(request.type())
                .location(request.location())
                .result(InterviewResult.PENDING)
                .notes(request.notes())
                .build();

        Interview saved = interviewRepository.save(interview);
        notificationService.notify(application.getUser(), NotificationType.INTERVIEW_SCHEDULED,
                "Entrevista agendada: " + application.getPosition(),
                "Entrevista " + saved.getType() + " para " + application.getPosition() + " em "
                        + saved.getScheduledAt() + (saved.getLocation() != null ? " (" + saved.getLocation() + ")" : "")
                        + ".");
        return InterviewResponse.from(saved);
    }

    public InterviewResponse update(User actor, UUID id, InterviewRequest request) {
        Interview interview = findManageable(actor, id);
        if (!interview.getJobApplication().getId().equals(request.jobApplicationId())) {
            throw new IllegalArgumentException("An interview cannot be moved to another application");
        }
        interview.setScheduledAt(request.scheduledAt());
        interview.setType(request.type());
        interview.setLocation(request.location());
        if (request.result() != null) {
            interview.setResult(request.result());
        }
        interview.setNotes(request.notes());
        JobApplication application = interview.getJobApplication();
        notificationService.notify(application.getUser(), NotificationType.INTERVIEW_UPDATED,
                "Entrevista atualizada: " + application.getPosition(),
                "Entrevista " + interview.getType() + " para " + application.getPosition() + " em "
                        + interview.getScheduledAt() + ". Resultado: " + interview.getResult() + ".");
        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public InterviewResponse findById(User actor, UUID id) {
        return InterviewResponse.from(findAccessible(actor, id));
    }

    @Transactional(readOnly = true)
    public Page<InterviewResponse> findAll(User actor, UUID jobApplicationId, Pageable pageable) {
        Page<Interview> result;
        if (jobApplicationId != null) {
            jobApplicationService.findAccessible(actor, jobApplicationId);
            result = interviewRepository.findByJobApplicationId(jobApplicationId, pageable);
        } else if (AccessPolicy.isAdmin(actor)) {
            result = interviewRepository.findAll(pageable);
        } else if (actor.getRole() == Role.COMPANY) {
            result = companyRepository.findByMemberUserId(actor.getId())
                    .map(company -> interviewRepository.findByJobApplicationCompanyId(company.getId(), pageable))
                    .orElse(Page.empty(pageable));
        } else {
            result = interviewRepository.findByJobApplicationUserId(actor.getId(), pageable);
        }
        return result.map(InterviewResponse::from);
    }

    public void delete(User actor, UUID id) {
        interviewRepository.delete(findManageable(actor, id));
    }

    private Interview findManageable(User actor, UUID id) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + id));
        jobApplicationService.findManageable(actor, interview.getJobApplication().getId());
        return interview;
    }

    private Interview findAccessible(User actor, UUID id) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + id));
        jobApplicationService.findAccessible(actor, interview.getJobApplication().getId());
        return interview;
    }
}
