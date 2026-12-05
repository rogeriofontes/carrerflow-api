package com.careerflow.application.services;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.application.dto.ResumeRequest;
import com.careerflow.application.dto.ResumeResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.Resume;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.ResumeRepository;
import com.careerflow.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ResumeService {

    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;

    public ResumeResponse create(User actor, ResumeRequest request) {
        Resume resume = Resume.builder()
                .user(findUser(AccessPolicy.resolveTargetUser(actor, request.userId())))
                .title(request.title())
                .contentUrl(request.contentUrl())
                .build();
        return ResumeResponse.from(resumeRepository.save(resume));
    }

    public ResumeResponse update(User actor, UUID id, ResumeRequest request) {
        Resume resume = findAccessible(actor, id);
        if (request.userId() != null && !request.userId().equals(resume.getUser().getId())) {
            resume.setUser(findUser(AccessPolicy.resolveTargetUser(actor, request.userId())));
        }
        resume.setTitle(request.title());
        resume.setContentUrl(request.contentUrl());
        return ResumeResponse.from(resume);
    }

    @Transactional(readOnly = true)
    public ResumeResponse findById(User actor, UUID id) {
        return ResumeResponse.from(findAccessible(actor, id));
    }

    @Transactional(readOnly = true)
    public Page<ResumeResponse> findAll(User actor, UUID userId, Pageable pageable) {
        UUID effectiveUserId = AccessPolicy.isAdmin(actor) ? userId : AccessPolicy.resolveTargetUser(actor, userId);
        Page<Resume> result = effectiveUserId != null
                ? resumeRepository.findByUserId(effectiveUserId, pageable)
                : resumeRepository.findAll(pageable);
        return result.map(ResumeResponse::from);
    }

    public void delete(User actor, UUID id) {
        resumeRepository.delete(findAccessible(actor, id));
    }

    private Resume findAccessible(User actor, UUID id) {
        Resume resume = resumeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found: " + id));
        AccessPolicy.requireAdminOr(actor, resume.getUser().getId());
        return resume;
    }

    private User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }
}
