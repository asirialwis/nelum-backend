package lk.nelum.banking.notification.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.notification.model.Notification;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByEventId(UUID eventId);

    List<Notification> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Limit limit);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.customerId = :customerId and n.readAt is null")
    void markAllRead(UUID customerId, Instant now);
}
