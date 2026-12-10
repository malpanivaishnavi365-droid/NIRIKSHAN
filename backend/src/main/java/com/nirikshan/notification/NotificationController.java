package com.nirikshan.notification;

import com.nirikshan.security.ProjectSecurityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Controller for querying and managing in-app notifications.
 */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final ProjectSecurityService projectSecurityService;

    @Autowired
    public NotificationController(NotificationService notificationService, ProjectSecurityService projectSecurityService) {
        this.notificationService = notificationService;
        this.projectSecurityService = projectSecurityService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getNotifications(
            Authentication authentication,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {

        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);
        String role = scope.primaryRole();

        List<Notification> list = notificationService.getNotificationsForUser(
                role, scope.district(), scope.state(), unreadOnly
        );

        int unreadCount = notificationService.getUnreadCount(role, scope.district(), scope.state());

        return ResponseEntity.ok(Map.of(
                "unreadCount", unreadCount,
                "totalRetrieved", list.size(),
                "notifications", list
        ));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Map<String, Object>> markAsRead(@PathVariable UUID id) {
        boolean updated = notificationService.markRead(id);
        return ResponseEntity.ok(Map.of(
                "id", id,
                "markedRead", updated
        ));
    }
}
