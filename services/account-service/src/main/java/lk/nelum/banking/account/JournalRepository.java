package lk.nelum.banking.account;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface JournalRepository extends JpaRepository<Journal, UUID> {

    Optional<Journal> findByReference(String reference);
}
