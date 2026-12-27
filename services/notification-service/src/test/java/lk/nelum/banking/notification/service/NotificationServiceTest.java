package lk.nelum.banking.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.notification.messaging.PaymentEvent;
import lk.nelum.banking.notification.model.Notification;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    @Test
    void saysWhatHappenedToTheMoney() {
        assertThat(notification("COMPLETED", null).getBody()).isEqualTo("LKR 12,500.00 was sent to S. FERNANDO.");
        assertThat(notification("REVERSED", "BENEFICIARY_ACCOUNT_INVALID").getBody()).contains("back in your account");
        assertThat(notification("FAILED", "INSUFFICIENT_FUNDS").getBody()).contains("not enough money");
    }

    private static Notification notification(String status, String failure) {
        return NotificationService.toNotification(new PaymentEvent(UUID.randomUUID(), UUID.randomUUID(), status,
                new BigDecimal("12500"), "LKR", "S. FERNANDO", failure, Instant.now(), null));
    }
}
