package lk.nelum.banking.account.repository;

import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.account.model.Journal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalRepository extends JpaRepository<Journal, UUID> {

    Optional<Journal> findByReference(String reference);
}
