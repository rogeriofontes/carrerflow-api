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
import com.careerflow.application.dto.ResumeDownloadLink;
import com.careerflow.domain.repositories.JobApplicationRepository;
import com.careerflow.domain.valueobjects.Role;
import com.careerflow.infrastructure.storage.ResumeFileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ResumeService {

    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final ResumeFileStorage fileStorage;
    private final JobApplicationRepository jobApplicationRepository;

    @Value("${careerflow.storage.link-ttl-seconds:300}")
    private long linkTtlSeconds;

    @Value("${careerflow.storage.max-resumes-per-user:10}")
    private long maxResumesPerUser;

    @Value("${careerflow.storage.max-resume-bytes:5242880}")
    private long maxResumeBytes;

    public ResumeResponse upload(User actor, UUID userId, String title, MultipartFile file) {
        if (title == null || title.isBlank() || title.length() > 180) {
            throw new IllegalArgumentException("Title is required (max 180 characters)");
        }
        byte[] content = readPdf(file);
        User owner = findUser(AccessPolicy.resolveTargetUser(actor, userId));
        if (!owner.isActive()) {
            throw new IllegalArgumentException("Account is inactive");
        }
        if (resumeRepository.countByUserIdAndFileKeyIsNotNull(owner.getId()) >= maxResumesPerUser) {
            throw new IllegalArgumentException("Limit of " + maxResumesPerUser + " uploaded resumes reached");
        }
        Resume resume = Resume.builder()
                .user(owner)
                .title(title)
                .fileName(safeFileName(file.getOriginalFilename()))
                .fileSize((long) content.length)
                .build();
        resume.setFileKey(fileStorage.store(content));
        Resume saved = resumeRepository.save(resume);
        String key = saved.getFileKey();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        fileStorage.delete(key);
                    }
                }
            });
        }
        return ResumeResponse.from(saved);
    }

    /** Owner, admin or a company the owner applied to may get a short-lived signed download link. */
    @Transactional(readOnly = true)
    public ResumeDownloadLink downloadLink(User actor, UUID id) {
        Resume resume = resumeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found: " + id));
        UUID ownerId = resume.getUser().getId();
        if (!(actor.getRole() == Role.COMPANY
                && jobApplicationRepository.existsByUserIdAndCompanyUserId(ownerId, actor.getId()))) {
            AccessPolicy.requireAdminOr(actor, ownerId);
        }
        if (resume.getFileKey() == null) {
            throw new IllegalArgumentException("Resume has no uploaded file");
        }
        Instant expiresAt = Instant.now().plusSeconds(linkTtlSeconds);
        long expires = expiresAt.getEpochSecond();
        String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/resumes/{id}/file")
                .queryParam("expires", expires)
                .queryParam("signature", fileStorage.sign(id, expires))
                .buildAndExpand(id).toUriString();
        return new ResumeDownloadLink(url, expiresAt);
    }

    /** Public endpoint guarded only by the signed link. */
    @Transactional(readOnly = true)
    public Resume downloadSigned(UUID id, long expires, String signature) {
        if (expires < Instant.now().getEpochSecond() || !fileStorage.verify(id, expires, signature)) {
            throw new SecurityException("Invalid or expired link");
        }
        Resume resume = resumeRepository.findById(id)
                .filter(r -> r.getFileKey() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found: " + id));
        resume.getUser().getId();
        return resume;
    }

    public byte[] readFile(Resume resume) {
        return fileStorage.read(resume.getFileKey());
    }

    private byte[] readPdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }
        if (file.getSize() > maxResumeBytes) {
            throw new IllegalArgumentException("File exceeds " + maxResumeBytes + " bytes");
        }
        try {
            byte[] content = file.getBytes();
            if (content.length < 5 || !new String(content, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
                throw new IllegalArgumentException("Only PDF files are accepted");
            }
            return content;
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read file", e);
        }
    }

    private static String safeFileName(String name) {
        String base = name == null ? "resume.pdf" : name.replaceAll("^.*[/\\\\]", "").replaceAll("[^\\w.\\- ]", "_");
        return base.length() > 255 ? base.substring(0, 255) : base;
    }

    public ResumeResponse create(User actor, ResumeRequest request) {
        if (request.contentUrl() == null || request.contentUrl().isBlank()) {
            throw new IllegalArgumentException("contentUrl is required (or use /resumes/upload for PDFs)");
        }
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
        if (request.contentUrl() != null && !request.contentUrl().isBlank()) {
            resume.setContentUrl(request.contentUrl());
        }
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
        Resume resume = findAccessible(actor, id);
        resumeRepository.delete(resume);
        deleteFileAfterCommit(resume.getFileKey());
    }

    /** Removes stored files only once the database delete has committed. */
    public void deleteFileAfterCommit(String key) {
        if (key == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            fileStorage.delete(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                fileStorage.delete(key);
            }
        });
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
