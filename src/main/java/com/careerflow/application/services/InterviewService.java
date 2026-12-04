package com.careerflow.application.services;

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

    public InterviewResponse create(User actor, InterviewRequest request) {
        Interview interview = Interview.builder()
                .jobApplication(jobApplicationService.findAccessible(actor, request.jobApplicationId()))
                .scheduledAt(request.scheduledAt())
                .type(request.type())
                .location(request.location())
                .result(request.result())
                .notes(request.notes())
                .build();

        return InterviewResponse.from(interviewRepository.save(interview));
    }

    public InterviewResponse update(User actor, UUID id, InterviewRequest request) {
        Interview interview = findAccessible(actor, id);
        interview.setJobApplication(jobApplicationService.findAccessible(actor, request.jobApplicationId()));
        interview.setScheduledAt(request.scheduledAt());
        interview.setType(request.type());
        interview.setLocation(request.location());
        interview.setResult(request.result());
        interview.setNotes(request.notes());
        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public InterviewResponse findById(User actor, UUID id) {
        return InterviewResponse.from(findAccessible(actor, id));
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> findAll(User actor, UUID jobApplicationId) {
        List<Interview> result;
        if (jobApplicationId != null) {
            jobApplicationService.findAccessible(actor, jobApplicationId);
            result = interviewRepository.findByJobApplicationId(jobApplicationId);
        } else if (AccessPolicy.isAdmin(actor)) {
            result = interviewRepository.findAll();
        } else if (actor.getRole() == Role.COMPANY) {
            result = companyRepository.findByUserId(actor.getId())
                    .map(Company::getId)
                    .map(interviewRepository::findByJobApplicationCompanyId)
                    .orElse(List.of());
        } else {
            result = interviewRepository.findByJobApplicationUserId(actor.getId());
        }
        return result.stream().map(InterviewResponse::from).toList();
    }

    public void delete(User actor, UUID id) {
        interviewRepository.delete(findAccessible(actor, id));
    }

    private Interview findAccessible(User actor, UUID id) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + id));
        jobApplicationService.findAccessible(actor, interview.getJobApplication().getId());
        return interview;
    }
}
