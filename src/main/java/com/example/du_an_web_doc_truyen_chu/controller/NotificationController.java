package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Notification;
import com.example.du_an_web_doc_truyen_chu.repository.NotificationRepository;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;

    @GetMapping
    @Transactional(readOnly = true)
    public String notifications(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }

        List<Map<String, Object>> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(userDetails.getId()).stream()
                .map(this::toViewModel)
                .toList();

        model.addAttribute("notifications", notifications);
        model.addAttribute("unreadCount", notifications.stream().filter(n -> (boolean) n.get("unread")).count());
        model.addAttribute("totalCount", notifications.size());

        return "notifications";
    }

    @PostMapping("/read")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> markAsRead(
            @RequestParam Long notificationId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false));
        }
        notificationService.markAsRead(userDetails.getId(), notificationId);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/read-all")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> markAllAsRead(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false));
        }
        notificationService.markAllAsRead(userDetails.getId());
        return ResponseEntity.ok(Map.of("success", true));
    }

    private Map<String, Object> toViewModel(Notification notification) {
        String type = switch (notification.getType()) {
            case STORY_UPDATE -> "update";
            case COMMENT_REPLY -> "social";
            case SYSTEM_ALERT, APPROVAL_STATUS -> "system";
            case REPORT_STATUS -> "report";
        };
        String icon = switch (notification.getType()) {
            case STORY_UPDATE -> "book";
            case COMMENT_REPLY -> "chat";
            case SYSTEM_ALERT, APPROVAL_STATUS -> "heart";
            case REPORT_STATUS -> "flag";
        };

        String message = notification.getMessage();
        if (message == null || message.isEmpty()) {
            message = notification.getTitle() != null ? notification.getTitle() : "Notification";
        }
        return Map.of(
                "id", notification.getId(),
                "type", type,
                "icon", icon,
                "message", message,
                "time", humanizeTime(notification.getCreatedAt()),
                "unread", !notification.isRead(),
                "link", notification.getRedirectUrl() == null ? "/notifications" : notification.getRedirectUrl()
        );
    }

    private String humanizeTime(java.time.LocalDateTime createdAt) {
        java.time.Duration duration = java.time.Duration.between(createdAt, java.time.LocalDateTime.now());
        long minutes = Math.max(0, duration.toMinutes());
        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + " minutes ago";
        long hours = duration.toHours();
        if (hours < 24) return hours + " hours ago";
        long days = duration.toDays();
        return days + " days ago";
    }
}
