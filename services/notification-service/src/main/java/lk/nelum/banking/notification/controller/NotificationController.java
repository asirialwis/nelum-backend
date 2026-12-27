package lk.nelum.banking.notification.controller;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.notification.repository.NotificationRepository;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController {

    private final NotificationRepository notifications;
    private final Clock clock;

    NotificationController(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    record NotificationView(UUID id, String title, String body, Instant createdAt, boolean read) {
    }

    @GetMapping
    List<NotificationView> recent(@AuthenticationPrincipal Jwt jwt) {
        return notifications.findByCustomerIdOrderByCreatedAtDesc(CurrentCustomer.from(jwt).customerId(),
                        Limit.of(50)).stream()
                .map(n -> new NotificationView(n.getId(), n.getTitle(), n.getBody(), n.getCreatedAt(),
                        n.getReadAt() != null))
                .toList();
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void markAllRead(@AuthenticationPrincipal Jwt jwt) {
        notifications.markAllRead(CurrentCustomer.from(jwt).customerId(), clock.instant());
    }
}
