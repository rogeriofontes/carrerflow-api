package com.careerflow.interfaces.rest;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.application.dto.ResumeRequest;
import com.careerflow.application.dto.ResumeResponse;
import com.careerflow.application.services.ResumeService;
import jakarta.validation.Valid;
import com.careerflow.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping
    public ResponseEntity<ResumeResponse> create(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody ResumeRequest request,
                                                 UriComponentsBuilder uriBuilder) {
        ResumeResponse response = resumeService.create(principal.user(), request);
        return ResponseEntity
                .created(uriBuilder.path("/resumes/{id}").buildAndExpand(response.id()).toUri())
                .body(response);
    }

    @GetMapping
    public Page<ResumeResponse> findAll(@AuthenticationPrincipal UserPrincipal principal,
                                        @RequestParam(required = false) UUID userId, Pageable pageable) {
        return resumeService.findAll(principal.user(), userId, Pageables.stable(pageable));
    }

    @GetMapping("/{id}")
    public ResumeResponse findById(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return resumeService.findById(principal.user(), id);
    }

    @PutMapping("/{id}")
    public ResumeResponse update(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id, @Valid @RequestBody ResumeRequest request) {
        return resumeService.update(principal.user(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        resumeService.delete(principal.user(), id);
        return ResponseEntity.noContent().build();
    }
}
