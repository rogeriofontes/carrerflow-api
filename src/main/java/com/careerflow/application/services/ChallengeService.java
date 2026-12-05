package com.careerflow.application.services;

import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.application.dto.ChallengeRequest;
import com.careerflow.application.dto.ChallengeResponse;
import com.careerflow.domain.entities.Challenge;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.ChallengeRepository;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.JobPostingRepository;
import com.careerflow.domain.valueobjects.Difficulty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChallengeService {

    private final ChallengeRepository challengeRepository;
    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;

    @Transactional
    public ChallengeResponse create(User actor, ChallengeRequest request) {
        UUID companyId = request.companyId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));
        AccessPolicy.requireAdminOrCompanyMember(actor, company);
        if (!company.isActive()) {
            throw new IllegalArgumentException("Company is inactive: " + company.getId());
        }

        Challenge challenge = Challenge.builder()
                .title(request.title())
                .description(request.description())
                .difficulty(request.difficulty())
                .skills(request.skills())
                .company(company)
                .deadline(request.deadline())
                .rubric(request.rubric())
                .build();

        challenge = challengeRepository.save(challenge);
        log.info("Challenge created: {}", challenge.getTitle());
        return toResponse(challenge);
    }

    @Transactional(readOnly = true)
    public ChallengeResponse findById(UUID id) {
        Challenge challenge = challengeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Challenge not found: " + id));
        return toResponse(challenge);
    }

    @Transactional(readOnly = true)
    public Page<ChallengeResponse> findAll(Pageable pageable) {
        return challengeRepository.findByActiveTrue(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ChallengeResponse> findByDifficulty(Difficulty difficulty, Pageable pageable) {
        return challengeRepository.findByDifficultyAndActiveTrue(difficulty, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ChallengeResponse> findBySkills(List<String> skills, Pageable pageable) {
        return challengeRepository.findBySkillsAndActive(skills, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ChallengeResponse> findByCompany(UUID companyId, Pageable pageable) {
        return challengeRepository.findByCompanyIdAndActiveTrue(companyId, pageable).map(this::toResponse);
    }

    @Transactional
    public ChallengeResponse update(User actor, UUID id, ChallengeRequest request) {
        Challenge challenge = challengeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Challenge not found: " + id));
        AccessPolicy.requireAdminOrCompanyMember(actor, challenge.getCompany());
        if (challenge.getCompany() == null || !challenge.getCompany().getId().equals(request.companyId())) {
            Company company = companyRepository.findById(request.companyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + request.companyId()));
            AccessPolicy.requireAdminOrCompanyMember(actor, company);
        if (!company.isActive()) {
            throw new IllegalArgumentException("Company is inactive: " + company.getId());
        }
            challenge.setCompany(company);
            jobPostingRepository.unlinkChallengeFromOtherCompanies(challenge.getId(), company.getId());
        }
        challenge.setTitle(request.title());
        challenge.setDescription(request.description());
        challenge.setDifficulty(request.difficulty());
        challenge.setSkills(new ArrayList<>(request.skills()));
        challenge.setDeadline(request.deadline());
        challenge.setRubric(request.rubric());
        return toResponse(challenge);
    }

    @Transactional
    public void deactivate(User actor, UUID id) {
        Challenge challenge = challengeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Challenge not found: " + id));
        AccessPolicy.requireAdminOrCompanyMember(actor, challenge.getCompany());
        challenge.setActive(false);
        challengeRepository.save(challenge);
    }

    @Transactional
    public ChallengeResponse activate(User actor, UUID id) {
        Challenge challenge = challengeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Challenge not found: " + id));
        AccessPolicy.requireAdminOrCompanyMember(actor, challenge.getCompany());
        if (challenge.getCompany() != null && !challenge.getCompany().isActive()) {
            throw new IllegalArgumentException("Company is inactive: " + challenge.getCompany().getId());
        }
        challenge.setActive(true);
        return toResponse(challenge);
    }

    private ChallengeResponse toResponse(Challenge challenge) {
        return new ChallengeResponse(
                challenge.getId(),
                challenge.getTitle(),
                challenge.getDescription(),
                challenge.getDifficulty(),
                challenge.getSkills(),
                challenge.getCompany() != null ? challenge.getCompany().getId() : null,
                challenge.isActive(),
                challenge.getDeadline(),
                challenge.getRubric()
        );
    }
}
