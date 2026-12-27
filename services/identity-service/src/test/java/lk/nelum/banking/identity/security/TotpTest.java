package lk.nelum.banking.identity.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class TotpTest {

    /** "12345678901234567890" in base32: the RFC 6238 appendix B test secret. */
    private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    void matchesRfc6238Vectors() {
        assertThat(Totp.generate(SECRET, 59 / 30)).isEqualTo("287082");
        assertThat(Totp.generate(SECRET, 1111111109L / 30)).isEqualTo("081804");
        assertThat(Totp.generate(SECRET, 20000000000L / 30)).isEqualTo("353130");
    }

    @Test
    void acceptsOneStepOfDriftButNotTwo() {
        Instant now = Instant.ofEpochSecond(3000); // step 100
        assertThat(Totp.verify(SECRET, Totp.generate(SECRET, 99), now, 0)).hasValue(99);
        assertThat(Totp.verify(SECRET, Totp.generate(SECRET, 101), now, 0)).hasValue(101);
        assertThat(Totp.verify(SECRET, Totp.generate(SECRET, 98), now, 0)).isEmpty();
    }

    @Test
    void aCodeWorksOnlyOnce() {
        Instant now = Instant.ofEpochSecond(3000);
        assertThat(Totp.verify(SECRET, Totp.generate(SECRET, 100), now, 100)).isEmpty();
    }
}
