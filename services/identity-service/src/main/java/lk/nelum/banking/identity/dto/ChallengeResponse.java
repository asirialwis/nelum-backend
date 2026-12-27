package lk.nelum.banking.identity.dto;

import java.time.Instant;
import java.util.UUID;

public record ChallengeResponse(UUID challengeId, Instant expiresAt) {
}
