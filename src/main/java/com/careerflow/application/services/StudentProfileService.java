package com.careerflow.application.services;

import org.springframework.data.domain.AuditorAware;
import com.careerflow.domain.repositories.InstitutionRepository;
import com.careerflow.domain.entities.Institution;
import com.careerflow.domain.valueobjects.Role;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.application.dto.StudentProfileRequest;
import com.careerflow.application.dto.StudentProfileResponse;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.SubmissionRepository;
import com.careerflow.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StudentProfileService {

    private final StudentProfileRepository studentProfileRepository;
    private final UserRepository userRepository;
    private final SubmissionRepository submissionRepository;
    private final InstitutionRepository institutionRepository;
    private final AuditorAware<String> auditorAware;

    @Transactional
    public StudentProfileResponse create(UUID userId, StudentProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        studentProfileRepository.findByUserId(userId).ifPresent(p -> {
            throw new IllegalArgumentException("Student profile already exists for user: " + userId);
        });

        StudentProfile profile = StudentProfile.builder()
                .user(user)
                .course(request.course())
                .institution(request.institution())
                .skills(request.skills())
                .build();

        profile = studentProfileRepository.save(profile);
        log.info("Student profile created for user: {}", userId);
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public StudentProfileResponse findByUserId(UUID userId) {
        StudentProfile profile = studentProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        return toResponse(profile);
    }

    /** Other students cannot read a profile; institutions only their linked students; companies and admins any. */
    @Transactional(readOnly = true)
    public StudentProfileResponse findById(User actor, UUID id) {
        StudentProfile profile = studentProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + id));
        if (actor.getRole() == Role.STUDENT) {
            AccessPolicy.requireAdminOr(actor, profile.getUser().getId());
        }
        if (actor.getRole() == Role.INSTITUTION && !isLinkedTo(profile, actor)) {
            throw new SecurityException("Access denied");
        }
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public Page<StudentProfileResponse> findAll(User actor, Pageable pageable) {
        if (actor.getRole() == Role.INSTITUTION) {
            UUID institutionId = institutionRepository.findByUserId(actor.getId()).map(Institution::getId).orElse(null);
            if (institutionId == null) {
                return Page.empty(pageable);
            }
            return studentProfileRepository.findByLinkedInstitutionId(institutionId, pageable).map(this::toResponse);
        }
        return studentProfileRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional
    public StudentProfileResponse joinInstitution(UUID userId, String inviteCode) {
        StudentProfile profile = studentProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        Institution institution = institutionRepository.findByInviteCode(inviteCode.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("Invalid invite code"));
        studentProfileRepository.setLinkedInstitution(profile.getId(), institution, profile.getUser().getEmail());
        return toResponse(reload(profile.getId()));
    }

    @Transactional
    public StudentProfileResponse leaveInstitution(UUID userId) {
        StudentProfile profile = studentProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        studentProfileRepository.setLinkedInstitution(profile.getId(), null, profile.getUser().getEmail());
        return toResponse(reload(profile.getId()));
    }

    private StudentProfile reload(UUID id) {
        return studentProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + id));
    }

    private static boolean isLinkedTo(StudentProfile profile, User institutionUser) {
        Institution linked = profile.getLinkedInstitution();
        return linked != null && linked.getUser().getId().equals(institutionUser.getId());
    }

    @Transactional
    public StudentProfileResponse update(UUID userId, StudentProfileRequest request) {
        StudentProfile profile = studentProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));

        profile.setCourse(request.course());
        profile.setInstitution(request.institution());
        profile.setSkills(request.skills());

        profile = studentProfileRepository.save(profile);
        return toResponse(profile);
    }

    /** Removes the profile together with its submissions and their evaluations. */
    @Transactional
    public void deleteByUserId(UUID userId) {
        StudentProfile profile = studentProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        delete(profile);
    }

    @Transactional
    public void deleteById(UUID id) {
        StudentProfile profile = studentProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + id));
        delete(profile);
    }

    private void delete(StudentProfile profile) {
        submissionRepository.deleteAll(submissionRepository.findAllByStudentId(profile.getId()));
        studentProfileRepository.delete(profile);
        log.info("Student profile deleted: {}", profile.getId());
    }

    @Transactional
    public void updateScore(UUID studentId, Double score, int challengesCompleted) {
        if (studentProfileRepository.updateScore(studentId, score, challengesCompleted,
                auditorAware.getCurrentAuditor().orElse("system")) == 0) {
            throw new ResourceNotFoundException("Student profile not found: " + studentId);
        }
    }

    private StudentProfileResponse toResponse(StudentProfile profile) {
        return StudentProfileResponse.from(profile);
    }
}
