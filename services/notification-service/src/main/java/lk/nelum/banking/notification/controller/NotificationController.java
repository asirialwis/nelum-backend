package lk.nelum.banking.notification.controller;

import java.util.List;
import lk.nelum.banking.notification.dto.NotificationResponse;
import lk.nelum.banking.notification.service.NotificationService;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController {

    private final NotificationService notifications;

    NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    List<NotificationResponse> recent(@AuthenticationPrincipal Jwt jwt) {
        return notifications.recent(CurrentCustomer.from(jwt).customerId()).stream()
                .map(NotificationResponse::of).toList();
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markAllRead(@AuthenticationPrincipal Jwt jwt) {
        notifications.markAllRead(CurrentCustomer.from(jwt).customerId());
    }
}
