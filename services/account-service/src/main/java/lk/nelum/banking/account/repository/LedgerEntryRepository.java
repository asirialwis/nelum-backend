package lk.nelum.banking.account.repository;

import java.util.UUID;
import lk.nelum.banking.account.model.LedgerEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    /** Keyset pagination: as fast on page 1000 as on page 1, and stable while new entries arrive. */
    Slice<LedgerEntry> findByAccountIdAndIdLessThanOrderByIdDesc(UUID accountId, long before, Pageable page);
}
