package lk.nelum.banking.identity.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.identity.model.MfaChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MfaChallengeRepository extends JpaRepository<MfaChallenge, UUID> {

    /** Row lock, so the same challenge cannot be completed twice in parallel. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from MfaChallenge c where c.id = :id")
    Optional<MfaChallenge> lockById(UUID id);
}
