package com.careerflow.application.services;

import com.careerflow.domain.valueobjects.Role;
import com.careerflow.application.exceptions.ResourceNotFoundException;
import com.careerflow.application.dto.SubmissionRequest;
import com.careerflow.application.dto.SubmissionResponse;
import com.careerflow.application.dto.StarEvaluationResponse;
import com.careerflow.domain.entities.Challenge;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.entities.Submission;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.events.SubmissionCreatedEvent;
import com.careerflow.domain.repositories.ChallengeRepository;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.StarEvaluationRepository;
import com.careerflow.domain.repositories.SubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ChallengeRepository challengeRepository;
    private final CompanyRepository companyRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final StarEvaluationRepository evaluationRepository;
    private final StudentProfileService studentProfileService;
    private final StarEvaluationService starEvaluationService;

    @Transactional
    public SubmissionResponse create(UUID userId, SubmissionRequest request) {
        StudentProfile student = studentProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));

        Challenge challenge = challengeRepository.findById(request.challengeId())
                .orElseThrow(() -> new ResourceNotFoundException("Challenge not found: " + request.challengeId()));
        if (!challenge.isActive()) {
            throw new IllegalArgumentException("Challenge is no longer active: " + challenge.getId());
        }
        challenge.requireBeforeDeadline(LocalDateTime.now());
        if (submissionRepository.existsByStudentIdAndChallengeId(student.getId(), challenge.getId())) {
            throw new IllegalArgumentException("Already submitted to this challenge; update the existing submission instead");
        }

        Submission submission = Submission.builder()
                .student(student)
                .challenge(challenge)
                .situation(request.situation())
                .task(request.task())
                .action(request.action())
                .result(request.result())
                .githubUrl(request.githubUrl())
                .build();

        submission = submissionRepository.save(submission);
        log.info("Submission created: {} for challenge: {}", submission.getId(), challenge.getTitle());

        starEvaluationService.markPending(submission);
        eventPublisher.publishEvent(new SubmissionCreatedEvent(
                submission.getId(), student.getId(), challenge.getId()));

        return toResponse(submission);
    }

    /** Updates the STAR answers and triggers a new evaluation. */
    @Transactional
    public SubmissionResponse update(User actor, UUID id, SubmissionRequest request) {
        Submission submission = findOwned(actor, id);
        if (!submission.getChallenge().getId().equals(request.challengeId())) {
            throw new IllegalArgumentException("The challenge of a submission cannot be changed");
        }
        submission.getChallenge().requireBeforeDeadline(LocalDateTime.now());
        submission.setSituation(request.situation());
        submission.setTask(request.task());
        submission.setAction(request.action());
        submission.setResult(request.result());
        submission.setGithubUrl(request.githubUrl());

        starEvaluationService.markPending(submission);
        eventPublisher.publishEvent(new SubmissionCreatedEvent(
                submission.getId(), submission.getStudent().getId(), submission.getChallenge().getId()));
        return toResponse(submission);
    }

    @Transactional
    public void delete(User actor, UUID id) {
        Submission submission = findOwned(actor, id);
        UUID studentId = submission.getStudent().getId();
        submissionRepository.delete(submission);
        submissionRepository.flush();
        studentProfileService.updateScore(studentId,
                evaluationRepository.findAverageScoreByStudentId(studentId).orElse(0.0),
                (int) submissionRepository.countDistinctChallengesByStudentId(studentId));
    }

    private Submission findOwned(User actor, UUID id) {
        Submission submission = submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + id));
        AccessPolicy.requireAdminOr(actor, submission.getStudent().getUser().getId());
        return submission;
    }

    @Transactional(readOnly = true)
    public SubmissionResponse findById(User actor, UUID id) {
        Submission submission = submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + id));
        AccessPolicy.requireCanReadSubmission(actor, submission);
        return toResponse(submission);
    }

    /** Companies only see the student's submissions to their own challenges. */
    @Transactional(readOnly = true)
    public Page<SubmissionResponse> findByStudent(User actor, UUID studentId, Pageable pageable) {
        if (!AccessPolicy.canReadAllSubmissions(actor)) {
            if (actor.getRole() == Role.COMPANY) {
                return companyRepository.findByMemberUserId(actor.getId())
                        .map(company -> submissionRepository.findByStudentIdAndChallengeCompanyId(
                                studentId, company.getId(), pageable).map(this::toResponse))
                        .orElse(Page.empty(pageable));
            }
            StudentProfile student = studentProfileRepository.findById(studentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + studentId));
            AccessPolicy.requireAdminOr(actor, student.getUser().getId());
        }
        return submissionRepository.findByStudentId(studentId, pageable).map(this::toResponse);
    }

    /** The challenge owner sees all submissions; other users only their own. */
    @Transactional(readOnly = true)
    public Page<SubmissionResponse> findByChallenge(User actor, UUID challengeId, Pageable pageable) {
        Challenge challenge = challengeRepository.findById(challengeId)
                .orElseThrow(() -> new ResourceNotFoundException("Challenge not found: " + challengeId));
        boolean owner = AccessPolicy.isCompanyMember(actor, challenge.getCompany());
        if (owner || AccessPolicy.canReadAllSubmissions(actor)) {
            return submissionRepository.findByChallengeId(challengeId, pageable).map(this::toResponse);
        }
        return submissionRepository.findByChallengeIdAndStudentUserId(challengeId, actor.getId(), pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<SubmissionResponse> findAll(Pageable pageable) {
        return submissionRepository.findAll(pageable).map(this::toResponse);
    }

    private SubmissionResponse toResponse(Submission submission) {
        StarEvaluationResponse evalResponse = null;
        if (submission.getEvaluation() != null) {
            var eval = submission.getEvaluation();
            evalResponse = StarEvaluationResponse.from(eval);
        }

        return new SubmissionResponse(
                submission.getId(),
                submission.getStudent().getId(),
                submission.getChallenge().getId(),
                submission.getSituation(),
                submission.getTask(),
                submission.getAction(),
                submission.getResult(),
                submission.getSubmittedAt(),
                evalResponse,
                submission.getGithubUrl()
        );
    }


}
