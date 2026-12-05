package com.careerflow.interfaces.rest;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.application.dto.UpdateApplicationStatusRequest;
import com.careerflow.application.dto.JobApplicationRequest;
import com.careerflow.application.dto.JobApplicationResponse;
import com.careerflow.application.services.JobApplicationService;
import com.careerflow.domain.entities.ApplicationStatus;
import jakarta.validation.Valid;
import com.careerflow.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/job-applications")
@RequiredArgsConstructor
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;

    @PostMapping
    public ResponseEntity<JobApplicationResponse> create(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody JobApplicationRequest request,
                                                         UriComponentsBuilder uriBuilder) {
        JobApplicationResponse response = jobApplicationService.create(principal.user(), request);
        return ResponseEntity
                .created(uriBuilder.path("/job-applications/{id}").buildAndExpand(response.id()).toUri())
                .body(response);
    }

    @GetMapping
    public Page<JobApplicationResponse> findAll(@AuthenticationPrincipal UserPrincipal principal,
                                                @RequestParam(required = false) UUID userId,
                                                @RequestParam(required = false) ApplicationStatus status,
                                                Pageable pageable) {
        return jobApplicationService.findAll(principal.user(), userId, status, Pageables.stable(pageable));
    }

    @GetMapping("/{id}")
    public JobApplicationResponse findById(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return jobApplicationService.findById(principal.user(), id);
    }

    @PutMapping("/{id}")
    public JobApplicationResponse update(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id,
                                         @Valid @RequestBody JobApplicationRequest request) {
        return jobApplicationService.update(principal.user(), id, request);
    }

    @PatchMapping("/{id}/status")
    public JobApplicationResponse changeStatus(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id,
                                               @Valid @RequestBody UpdateApplicationStatusRequest request) {
        return jobApplicationService.changeStatus(principal.user(), id, request.status());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        jobApplicationService.delete(principal.user(), id);
        return ResponseEntity.noContent().build();
    }
}
