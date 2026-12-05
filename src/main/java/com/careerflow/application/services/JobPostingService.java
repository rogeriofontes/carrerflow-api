package com.careerflow.application.services;

import com.careerflow.application.dto.JobPostingRequest;
import com.careerflow.application.dto.JobPostingResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.JobPosting;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import com.careerflow.domain.entities.Challenge;
import com.careerflow.domain.repositories.ChallengeRepository;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class JobPostingService {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final ChallengeRepository challengeRepository;

    public JobPostingResponse create(User actor, JobPostingRequest request) {
        JobPosting posting = new JobPosting();
        posting.setCompany(findOwnedCompany(actor, request.companyId()));
        apply(posting, request);
        return JobPostingResponse.from(jobPostingRepository.save(posting));
    }

    public JobPostingResponse update(User actor, UUID id, JobPostingRequest request) {
        JobPosting posting = findOwned(actor, id);
        if (!posting.getCompany().getId().equals(request.companyId())) {
            posting.setCompany(findOwnedCompany(actor, request.companyId()));
        }
        apply(posting, request);
        return JobPostingResponse.from(posting);
    }

    public void deactivate(User actor, UUID id) {
        findOwned(actor, id).setActive(false);
    }

    @Transactional(readOnly = true)
    public JobPostingResponse findById(UUID id) {
        return JobPostingResponse.from(findEntity(id));
    }

    @Transactional(readOnly = true)
    public Page<JobPostingResponse> findAll(UUID companyId, List<String> skills, Pageable pageable) {
        Page<JobPosting> page;
        if (companyId != null) {
            page = jobPostingRepository.findByCompanyIdAndActiveTrue(companyId, pageable);
        } else if (skills != null && !skills.isEmpty()) {
            page = jobPostingRepository.findBySkillsAndActive(skills, pageable);
        } else {
            page = jobPostingRepository.findByActiveTrue(pageable);
        }
        return page.map(JobPostingResponse::from);
    }

    JobPosting findEntity(UUID id) {
        return jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + id));
    }

    private JobPosting findOwned(User actor, UUID id) {
        JobPosting posting = findEntity(id);
        AccessPolicy.requireAdminOrCompanyMember(actor, posting.getCompany());
        return posting;
    }

    private Company findOwnedCompany(User actor, UUID companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));
        AccessPolicy.requireAdminOrCompanyMember(actor, company);
        if (!company.isActive()) {
            throw new IllegalArgumentException("Company is inactive: " + companyId);
        }
        return company;
    }

    private void apply(JobPosting posting, JobPostingRequest request) {
        if (request.salaryMin() != null && request.salaryMax() != null
                && request.salaryMin().compareTo(request.salaryMax()) > 0) {
            throw new IllegalArgumentException("salaryMin must be less than or equal to salaryMax");
        }
        posting.setTitle(request.title());
        posting.setDescription(request.description());
        posting.setLocation(request.location());
        posting.setWorkMode(request.workMode());
        posting.setEmploymentType(request.employmentType());
        posting.setSalaryMin(request.salaryMin());
        posting.setSalaryMax(request.salaryMax());
        posting.setSkills(request.skills() != null ? new ArrayList<>(request.skills()) : new ArrayList<>());
        if (request.challengeIds() != null) {
            posting.setChallenges(new ArrayList<>(resolveChallenges(posting, request.challengeIds())));
        } else {
            posting.getChallenges().removeIf(c -> !sameCompany(c, posting));
        }
    }

    private List<Challenge> resolveChallenges(JobPosting posting, List<UUID> ids) {
        List<UUID> distinct = ids.stream().distinct().toList();
        List<Challenge> challenges = challengeRepository.findAllById(distinct);
        if (challenges.size() != distinct.size()) {
            throw new IllegalArgumentException("One or more challenges were not found");
        }
        for (Challenge challenge : challenges) {
            if (!sameCompany(challenge, posting)) {
                throw new IllegalArgumentException("Challenge belongs to another company: " + challenge.getId());
            }
            if (!challenge.isActive()) {
                throw new IllegalArgumentException("Challenge is not active: " + challenge.getId());
            }
        }
        return challenges;
    }

    private static boolean sameCompany(Challenge challenge, JobPosting posting) {
        return challenge.getCompany() != null && challenge.getCompany().getId().equals(posting.getCompany().getId());
    }
}
