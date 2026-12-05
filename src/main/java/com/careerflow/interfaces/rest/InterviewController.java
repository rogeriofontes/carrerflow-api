package com.careerflow.interfaces.rest;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.careerflow.application.dto.InterviewRequest;
import com.careerflow.application.dto.InterviewResponse;
import com.careerflow.application.services.InterviewService;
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
@RequestMapping("/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @PostMapping
    public ResponseEntity<InterviewResponse> create(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody InterviewRequest request,
                                                    UriComponentsBuilder uriBuilder) {
        InterviewResponse response = interviewService.create(principal.user(), request);
        return ResponseEntity
                .created(uriBuilder.path("/interviews/{id}").buildAndExpand(response.id()).toUri())
                .body(response);
    }

    @GetMapping
    public Page<InterviewResponse> findAll(@AuthenticationPrincipal UserPrincipal principal,
                                           @RequestParam(required = false) UUID jobApplicationId, Pageable pageable) {
        return interviewService.findAll(principal.user(), jobApplicationId, Pageables.stable(pageable));
    }

    @GetMapping("/{id}")
    public InterviewResponse findById(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return interviewService.findById(principal.user(), id);
    }

    @PutMapping("/{id}")
    public InterviewResponse update(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id, @Valid @RequestBody InterviewRequest request) {
        return interviewService.update(principal.user(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        interviewService.delete(principal.user(), id);
        return ResponseEntity.noContent().build();
    }
}
