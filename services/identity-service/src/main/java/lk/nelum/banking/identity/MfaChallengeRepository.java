package lk.nelum.banking.identity;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface MfaChallengeRepository extends JpaRepository<MfaChallenge, UUID> {
}
