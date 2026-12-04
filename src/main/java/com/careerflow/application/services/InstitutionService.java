package com.careerflow.application.services;

import com.careerflow.application.dto.InstitutionRequest;
import com.careerflow.application.dto.InstitutionResponse;
import com.careerflow.application.dto.StudentProfileResponse;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.domain.entities.Institution;
import com.careerflow.domain.valueobjects.Role;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.InstitutionRepository;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class InstitutionService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final InstitutionRepository institutionRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final UserRepository userRepository;

    @Transactional
    public InstitutionResponse create(UUID userId, InstitutionRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (user.getRole() != Role.INSTITUTION) {
            throw new IllegalArgumentException("Only INSTITUTION users can own an institution profile");
        }
        if (institutionRepository.findByUserId(userId).isPresent()) {
            throw new IllegalArgumentException("Institution profile already exists for user: " + userId);
        }
        Institution institution = Institution.builder()
                .user(user)
                .name(request.name())
                .description(request.description())
                .website(request.website())
                .inviteCode(newInviteCode())
                .build();
        institution = institutionRepository.save(institution);
        log.info("Institution created: {}", institution.getName());
        return toResponse(institution, true);
    }

    @Transactional(readOnly = true)
    public InstitutionResponse findMine(UUID userId) {
        return toResponse(requireByUser(userId), true);
    }

    @Transactional(readOnly = true)
    public InstitutionResponse findById(User actor, UUID id) {
        Institution institution = requireById(id);
        return toResponse(institution, canManage(actor, institution));
    }

    @Transactional(readOnly = true)
    public Page<InstitutionResponse> findAll(User actor, Pageable pageable) {
        return institutionRepository.findAll(pageable)
                .map(institution -> toResponse(institution, canManage(actor, institution)));
    }

    @Transactional
    public InstitutionResponse update(User actor, UUID id, InstitutionRequest request) {
        Institution institution = requireById(id);
        AccessPolicy.requireAdminOr(actor, institution.getUser().getId());
        institution.setName(request.name());
        institution.setDescription(request.description());
        institution.setWebsite(request.website());
        return toResponse(institutionRepository.save(institution), true);
    }

    /** Invalidates the previous code; students already linked stay linked. */
    @Transactional
    public InstitutionResponse regenerateInviteCode(User actor, UUID id) {
        Institution institution = requireById(id);
        AccessPolicy.requireAdminOr(actor, institution.getUser().getId());
        institution.setInviteCode(newInviteCode());
        return toResponse(institutionRepository.save(institution), true);
    }

    @Transactional(readOnly = true)
    public Page<StudentProfileResponse> findStudents(User actor, UUID id, Pageable pageable) {
        Institution institution = requireById(id);
        AccessPolicy.requireAdminOr(actor, institution.getUser().getId());
        return studentProfileRepository.findByLinkedInstitutionId(institution.getId(), pageable)
                .map(StudentProfileResponse::from);
    }

    @Transactional
    public void removeStudent(User actor, UUID id, UUID studentProfileId) {
        Institution institution = requireById(id);
        AccessPolicy.requireAdminOr(actor, institution.getUser().getId());
        StudentProfile profile = studentProfileRepository.findById(studentProfileId)
                .filter(p -> p.getLinkedInstitution() != null
                        && Objects.equals(p.getLinkedInstitution().getId(), institution.getId()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student " + studentProfileId + " is not linked to institution " + id));
        profile.setLinkedInstitution(null);
        studentProfileRepository.save(profile);
    }

    /** Admin only: students are unlinked, their profiles are kept. */
    @Transactional
    public void deleteById(UUID id) {
        Institution institution = requireById(id);
        studentProfileRepository.unlinkInstitution(institution.getId());
        institutionRepository.delete(institution);
        log.info("Institution deleted: {}", id);
    }

    @Transactional(readOnly = true)
    public Institution requireByUser(UUID userId) {
        return institutionRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Institution not found for user: " + userId));
    }

    private Institution requireById(UUID id) {
        return institutionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Institution not found: " + id));
    }

    /** The owner only while it still holds the INSTITUTION role (a demoted account loses access). */
    private static boolean canManage(User actor, Institution institution) {
        return AccessPolicy.isAdmin(actor)
                || (actor.getRole() == Role.INSTITUTION && Objects.equals(actor.getId(), institution.getUser().getId()));
    }

    private String newInviteCode() {
        String code;
        do {
            StringBuilder builder = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                builder.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            code = builder.toString();
        } while (institutionRepository.existsByInviteCode(code));
        return code;
    }

    private InstitutionResponse toResponse(Institution institution, boolean includeInviteCode) {
        return new InstitutionResponse(
                institution.getId(),
                institution.getUser().getId(),
                institution.getName(),
                institution.getDescription(),
                institution.getWebsite(),
                includeInviteCode ? institution.getInviteCode() : null,
                studentProfileRepository.countByLinkedInstitutionId(institution.getId())
        );
    }
}
