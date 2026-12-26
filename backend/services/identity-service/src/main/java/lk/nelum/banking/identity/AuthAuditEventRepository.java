package lk.nelum.banking.identity;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface AuthAuditEventRepository extends JpaRepository<AuthAuditEvent, UUID> {
}
