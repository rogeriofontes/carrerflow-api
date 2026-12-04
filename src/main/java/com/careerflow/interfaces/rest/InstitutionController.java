package com.careerflow.interfaces.rest;

import com.careerflow.application.dto.InstitutionRequest;
import com.careerflow.application.dto.InstitutionResponse;
import com.careerflow.application.dto.StudentProfileResponse;
import com.careerflow.application.services.InstitutionService;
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

import java.util.UUID;

@RestController
@RequestMapping("/institutions")
@RequiredArgsConstructor
@Tag(name = "Institutions", description = "Educational institutions and linked students")
public class InstitutionController {

    private final InstitutionService institutionService;

    @PostMapping
    @PreAuthorize("hasRole('INSTITUTION')")
    @Operation(summary = "Create the institution profile of the current user")
    public ResponseEntity<InstitutionResponse> create(@AuthenticationPrincipal UserPrincipal principal,
                                                      @Valid @RequestBody InstitutionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(institutionService.create(principal.user().getId(), request));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('INSTITUTION')")
    @Operation(summary = "Get the current institution (with invite code)")
    public ResponseEntity<InstitutionResponse> findMine(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(institutionService.findMine(principal.user().getId()));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('INSTITUTION')")
    @Operation(summary = "Update the current institution")
    public ResponseEntity<InstitutionResponse> updateMine(@AuthenticationPrincipal UserPrincipal principal,
                                                          @Valid @RequestBody InstitutionRequest request) {
        return ResponseEntity.ok(institutionService.update(principal.user(), myId(principal), request));
    }

    @PostMapping("/me/invite-code")
    @PreAuthorize("hasRole('INSTITUTION')")
    @Operation(summary = "Generate a new invite code (the previous one stops working)")
    public ResponseEntity<InstitutionResponse> regenerateMyInviteCode(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(institutionService.regenerateInviteCode(principal.user(), myId(principal)));
    }

    @GetMapping("/me/students")
    @PreAuthorize("hasRole('INSTITUTION')")
    @Operation(summary = "List students linked to the current institution")
    public ResponseEntity<Page<StudentProfileResponse>> findMyStudents(@AuthenticationPrincipal UserPrincipal principal,
                                                                       Pageable pageable) {
        return ResponseEntity.ok(institutionService.findStudents(principal.user(), myId(principal), pageable));
    }

    @DeleteMapping("/me/students/{studentProfileId}")
    @PreAuthorize("hasRole('INSTITUTION')")
    @Operation(summary = "Unlink a student from the current institution")
    public ResponseEntity<Void> removeMyStudent(@AuthenticationPrincipal UserPrincipal principal,
                                                @PathVariable UUID studentProfileId) {
        institutionService.removeStudent(principal.user(), myId(principal), studentProfileId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "List institutions")
    public ResponseEntity<Page<InstitutionResponse>> findAll(@AuthenticationPrincipal UserPrincipal principal,
                                                             Pageable pageable) {
        return ResponseEntity.ok(institutionService.findAll(principal.user(), pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get institution by ID")
    public ResponseEntity<InstitutionResponse> findById(@AuthenticationPrincipal UserPrincipal principal,
                                                        @PathVariable UUID id) {
        return ResponseEntity.ok(institutionService.findById(principal.user(), id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update an institution (Admin only)")
    public ResponseEntity<InstitutionResponse> update(@AuthenticationPrincipal UserPrincipal principal,
                                                      @PathVariable UUID id,
                                                      @Valid @RequestBody InstitutionRequest request) {
        return ResponseEntity.ok(institutionService.update(principal.user(), id, request));
    }

    @GetMapping("/{id}/students")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List students linked to an institution (Admin only)")
    public ResponseEntity<Page<StudentProfileResponse>> findStudents(@AuthenticationPrincipal UserPrincipal principal,
                                                                     @PathVariable UUID id, Pageable pageable) {
        return ResponseEntity.ok(institutionService.findStudents(principal.user(), id, pageable));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete an institution; students are unlinked (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        institutionService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private UUID myId(UserPrincipal principal) {
        return institutionService.requireByUser(principal.user().getId()).getId();
    }
}
