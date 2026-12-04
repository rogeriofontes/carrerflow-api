package com.careerflow.interfaces.rest;

import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.application.services.JobPostingPipelineService;
import com.careerflow.application.dto.PostingMatchResponse;
import com.careerflow.application.dto.PostingCandidateResponse;
import com.careerflow.application.dto.JobPostingRequest;
import com.careerflow.application.dto.JobPostingResponse;
import com.careerflow.application.services.JobPostingService;
import com.careerflow.infrastructure.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/job-postings")
@RequiredArgsConstructor
@Tag(name = "Job Postings", description = "Job posting (vagas) management")
public class JobPostingController {

    private final JobPostingService jobPostingService;
    private final JobPostingPipelineService pipelineService;

    @GetMapping("/{id}/applications")
    @PreAuthorize("hasRole('COMPANY') or hasRole('ADMIN')")
    @Operation(summary = "Candidates of a posting with profile, STAR score, skill match and resumes")
    public ResponseEntity<Page<PostingCandidateResponse>> findCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @RequestParam(required = false) ApplicationStatus status,
            Pageable pageable) {
        return ResponseEntity.ok(pipelineService.findCandidates(principal.user(), id, status, pageable));
    }

    @GetMapping("/{id}/matches")
    @PreAuthorize("hasRole('COMPANY') or hasRole('ADMIN')")
    @Operation(summary = "Students matching the posting skills who have not applied yet")
    public ResponseEntity<Page<PostingMatchResponse>> findMatches(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @RequestParam(required = false) Double minScore,
            @RequestParam(required = false) Integer minChallengesCompleted,
            Pageable pageable) {
        return ResponseEntity.ok(pipelineService.findMatches(principal.user(), id, minScore,
                minChallengesCompleted, pageable));
    }

    @PostMapping
    @PreAuthorize("hasRole('COMPANY') or hasRole('ADMIN')")
    @Operation(summary = "Create a job posting")
    public ResponseEntity<JobPostingResponse> create(@AuthenticationPrincipal UserPrincipal principal,
                                                     @Valid @RequestBody JobPostingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobPostingService.create(principal.user(), request));
    }

    @GetMapping
    @Operation(summary = "List active job postings, optionally by company or skills")
    public ResponseEntity<Page<JobPostingResponse>> findAll(@RequestParam(required = false) UUID companyId,
                                                            @RequestParam(required = false) List<String> skills,
                                                            Pageable pageable) {
        return ResponseEntity.ok(jobPostingService.findAll(companyId, skills, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get job posting by ID")
    public ResponseEntity<JobPostingResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(jobPostingService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('COMPANY') or hasRole('ADMIN')")
    @Operation(summary = "Update a job posting")
    public ResponseEntity<JobPostingResponse> update(@AuthenticationPrincipal UserPrincipal principal,
                                                     @PathVariable UUID id,
                                                     @Valid @RequestBody JobPostingRequest request) {
        return ResponseEntity.ok(jobPostingService.update(principal.user(), id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('COMPANY') or hasRole('ADMIN')")
    @Operation(summary = "Deactivate a job posting")
    public ResponseEntity<Void> deactivate(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        jobPostingService.deactivate(principal.user(), id);
        return ResponseEntity.noContent().build();
    }
}
