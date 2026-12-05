package com.careerflow.interfaces.rest;

import com.careerflow.application.dto.NotificationResponse;
import com.careerflow.application.services.NotificationService;
import com.careerflow.infrastructure.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app notifications of the current user")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "List my notifications (newest first)")
    public ResponseEntity<Page<NotificationResponse>> findMine(@AuthenticationPrincipal UserPrincipal principal,
                                                               @RequestParam(defaultValue = "false") boolean unread,
                                                               @PageableDefault(size = 20, sort = "createdDate",
                                                                       direction = Sort.Direction.DESC)
                                                               Pageable pageable) {
        return ResponseEntity.ok(notificationService.findMine(principal.user(), unread, Pageables.stable(pageable)));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Number of unread notifications")
    public ResponseEntity<Map<String, Long>> countUnread(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(Map.of("unread", notificationService.countUnread(principal.user())));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark one of my notifications as read")
    public ResponseEntity<NotificationResponse> markRead(@AuthenticationPrincipal UserPrincipal principal,
                                                         @PathVariable UUID id) {
        return ResponseEntity.ok(notificationService.markRead(principal.user(), id));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all my notifications as read")
    public ResponseEntity<Map<String, Integer>> markAllRead(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(Map.of("updated", notificationService.markAllRead(principal.user())));
    }
}
