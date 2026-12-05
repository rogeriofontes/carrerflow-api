package com.careerflow.application.services;

import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.application.dto.CompanyRequest;
import com.careerflow.application.dto.CompanyResponse;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.careerflow.application.dto.RecruiterResponse;
import com.careerflow.domain.repositories.ChallengeRepository;
import com.careerflow.domain.repositories.JobPostingRepository;
import com.careerflow.domain.valueobjects.Cnpj;
import com.careerflow.domain.valueobjects.Role;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ChallengeRepository challengeRepository;

    @Transactional
    public CompanyResponse create(UUID userId, CompanyRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (companyRepository.findByMemberUserId(userId).isPresent()) {
            throw new IllegalArgumentException("User already owns or recruits for a company: " + userId);
        }
        String cnpj = uniqueCnpj(request.cnpj(), null);

        Company company = Company.builder()
                .user(user)
                .name(request.name())
                .segment(request.segment())
                .description(request.description())
                .website(request.website())
                .cnpj(cnpj)
                .build();

        company = companyRepository.save(company);
        log.info("Company created: {}", company.getName());
        return toResponse(company);
    }

    @Transactional(readOnly = true)
    public CompanyResponse findByUserId(UUID userId) {
        Company company = companyRepository.findByMemberUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found for user: " + userId));
        return toResponse(company);
    }

    @Transactional(readOnly = true)
    public CompanyResponse findById(UUID id) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + id));
        return toResponse(company);
    }

    @Transactional(readOnly = true)
    public Page<CompanyResponse> findAll(Pageable pageable) {
        return companyRepository.findByActiveTrue(pageable).map(this::toResponse);
    }

    @Transactional
    public CompanyResponse update(UUID userId, CompanyRequest request) {
        Company company = companyRepository.findByMemberUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found for user: " + userId));
        if (!company.isOwner(userId)) {
            throw new SecurityException("Only the company owner can edit the profile");
        }
        apply(company, request);
        return toResponse(companyRepository.save(company));
    }

    @Transactional
    public CompanyResponse updateById(User actor, UUID id, CompanyRequest request) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + id));
        AccessPolicy.requireAdminOr(actor, company.getUser().getId());
        apply(company, request);
        return toResponse(companyRepository.save(company));
    }

    @Transactional(readOnly = true)
    public Page<CompanyResponse> findAllByUserId(UUID userId, Pageable pageable) {
        return companyRepository.findAllByUserId(userId, pageable).map(this::toResponse);
    }

    /** Soft delete: the company leaves listings and its job postings and challenges are deactivated. */
    @Transactional
    public void deleteById(UUID id) {
        Company company = find(id);
        company.setActive(false);
        company.setDeletedAt(LocalDateTime.now());
        jobPostingRepository.deactivateByCompanyId(id);
        challengeRepository.deactivateByCompanyId(id);
    }

    @Transactional(readOnly = true)
    public List<RecruiterResponse> listRecruiters(User actor, UUID companyId) {
        Company company = find(companyId);
        AccessPolicy.requireAdminOrCompanyMember(actor, company);
        return company.members().stream().map(u -> RecruiterResponse.from(u, company.isOwner(u.getId()))).toList();
    }

    @Transactional
    public RecruiterResponse addRecruiter(User actor, UUID companyId, String email) {
        Company company = find(companyId);
        AccessPolicy.requireAdminOr(actor, company.getUser().getId());
        User recruiter = userRepository.findByEmail(email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
        if (recruiter.getRole() != Role.COMPANY || !recruiter.isActive()) {
            throw new IllegalArgumentException("Recruiters must be active COMPANY users");
        }
        if (companyRepository.findByMemberUserId(recruiter.getId()).isPresent()) {
            throw new IllegalArgumentException("User already owns or recruits for a company");
        }
        company.getRecruiters().add(recruiter);
        return RecruiterResponse.from(recruiter, false);
    }

    /** The owner or an admin removes a recruiter; a recruiter may also leave on their own. */
    @Transactional
    public void removeRecruiter(User actor, UUID companyId, UUID userId) {
        Company company = find(companyId);
        AccessPolicy.requireAdminOr(actor, company.getUser().getId(), userId);
        if (!company.getRecruiters().removeIf(r -> r.getId().equals(userId))) {
            throw new ResourceNotFoundException("Recruiter not found: " + userId);
        }
    }

    private Company find(UUID id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + id));
    }

    private void apply(Company company, CompanyRequest request) {
        company.setName(request.name());
        company.setSegment(request.segment());
        company.setDescription(request.description());
        company.setWebsite(request.website());
        if (request.cnpj() != null) {
            company.setCnpj(uniqueCnpj(request.cnpj(), company.getId()));
        }
    }

    private String uniqueCnpj(String value, UUID companyId) {
        String cnpj = Cnpj.normalize(value);
        if (cnpj != null && (companyId == null
                ? companyRepository.existsByCnpj(cnpj)
                : companyRepository.existsByCnpjAndIdNot(cnpj, companyId))) {
            throw new IllegalArgumentException("CNPJ already registered");
        }
        return cnpj;
    }

    private CompanyResponse toResponse(Company company) {
        return new CompanyResponse(
                company.getId(),
                company.getUser().getId(),
                company.getName(),
                company.getSegment(),
                company.getDescription(),
                company.getWebsite(),
                company.getCnpj(),
                company.isActive()
        );
    }


}
