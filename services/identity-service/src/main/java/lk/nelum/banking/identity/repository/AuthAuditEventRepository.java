package lk.nelum.banking.identity.repository;

import java.util.UUID;
import lk.nelum.banking.identity.model.AuthAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthAuditEventRepository extends JpaRepository<AuthAuditEvent, UUID> {
}
