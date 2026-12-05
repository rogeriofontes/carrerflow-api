package com.careerflow.interfaces.rest;

import com.careerflow.application.dto.ChangePasswordRequest;
import com.careerflow.application.dto.ConsentResponse;
import com.careerflow.application.dto.DeleteAccountRequest;
import com.careerflow.application.dto.UpdateRoleRequest;
import com.careerflow.application.dto.UpdateUserRequest;
import com.careerflow.application.dto.UserResponse;
import com.careerflow.application.services.PrivacyService;
import com.careerflow.application.services.UserService;
import com.careerflow.infrastructure.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User management endpoints")
public class UserController {

    private final UserService userService;
    private final PrivacyService privacyService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all users (Admin only)")
    public ResponseEntity<Page<UserResponse>> findAll(Pageable pageable) {
        return ResponseEntity.ok(userService.findAll(pageable));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user profile")
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(userService.findByEmail(principal.getUsername()));
    }

    @PutMapping("/me")
    @Operation(summary = "Update current user name")
    public ResponseEntity<UserResponse> updateCurrentUser(@AuthenticationPrincipal UserPrincipal principal,
                                                          @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(userService.updateProfile(principal.user().getId(), request.name()));
    }

    @PatchMapping("/me/password")
    @Operation(summary = "Change current user password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(principal.user().getId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/consent")
    @Operation(summary = "Terms of use / privacy policy version accepted by the current user (LGPD)")
    public ResponseEntity<ConsentResponse> getConsent(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(privacyService.getConsent(principal.user().getId()));
    }

    @PostMapping("/me/consent")
    @Operation(summary = "Accept the current terms of use / privacy policy version")
    public ResponseEntity<ConsentResponse> acceptConsent(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(privacyService.acceptCurrentTerms(principal.user().getId()));
    }

    @GetMapping("/me/export")
    @Operation(summary = "Export all personal data of the current user (LGPD portability)")
    public ResponseEntity<Map<String, Object>> exportMyData(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"careerflow-my-data.json\"")
                .body(privacyService.export(principal.user().getId()));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Delete my account: personal data is erased/anonymized and all sessions end (LGPD)")
    public ResponseEntity<Void> deleteMyAccount(@AuthenticationPrincipal UserPrincipal principal,
                                                @Valid @RequestBody DeleteAccountRequest request) {
        privacyService.deleteOwnAccount(principal.user().getId(), request.currentPassword());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/personal-data")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Erase/anonymize a user's personal data on the holder's request (admin)")
    public ResponseEntity<Void> anonymize(@PathVariable UUID id) {
        privacyService.anonymize(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get user by ID (Admin only)")
    public ResponseEntity<UserResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(userService.findById(id));
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change user role (Admin only)")
    public ResponseEntity<UserResponse> changeRole(@PathVariable UUID id,
                                                   @Valid @RequestBody UpdateRoleRequest request) {
        return ResponseEntity.ok(userService.changeRole(id, request.role()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Deactivate user (Admin only)")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        userService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
