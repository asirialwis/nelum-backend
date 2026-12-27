package lk.nelum.banking.account.repository;

import java.util.List;
import java.util.UUID;
import lk.nelum.banking.account.model.LedgerEntry;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    /** Keyset pagination: as fast on page 1000 as on page 1, and stable while new entries arrive. */
    List<LedgerEntry> findByAccountIdAndIdLessThanOrderByIdDesc(UUID accountId, long before, Limit limit);
}
