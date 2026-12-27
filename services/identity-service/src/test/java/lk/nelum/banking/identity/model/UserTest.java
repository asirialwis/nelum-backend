package lk.nelum.banking.identity.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.identity.security.Totp;
import org.junit.jupiter.api.Test;

class UserTest {

    private static final Duration LOCK = Duration.ofMinutes(15);
    private final Instant now = Instant.parse("2026-12-26T10:00:00Z");
    private final User user = new User(UUID.randomUUID(), UUID.randomUUID(), "nimal", "hash",
            "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", now);

    @Test
    void locksAfterTooManyFailuresAndUnlocksLater() {
        assertThat(user.recordFailure(3, LOCK, now)).isFalse();
        assertThat(user.recordFailure(3, LOCK, now)).isFalse();
        assertThat(user.recordFailure(3, LOCK, now)).isTrue();

        assertThat(user.canAuthenticate(now.plusSeconds(1))).isFalse();
        assertThat(user.canAuthenticate(now.plus(LOCK))).isTrue();
    }

    @Test
    void oneTimeCodeCannotBeReplayed() {
        String code = Totp.generate("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", now.getEpochSecond() / 30);
        assertThat(user.useTotp(code, now)).isTrue();
        assertThat(user.useTotp(code, now)).isFalse();
    }
}
