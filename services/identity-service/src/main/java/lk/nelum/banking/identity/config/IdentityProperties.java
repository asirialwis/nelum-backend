package lk.nelum.banking.identity.config;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Keys are base64 DER (PKCS#8 private, SPKI public) on curve P-256. */
@ConfigurationProperties("nelum.identity")
public record IdentityProperties(
        String jwtPrivateKey, String jwtPublicKey,
        String credentialPrivateKey, String credentialPublicKey,
        Duration accessTokenTtl, Duration refreshTokenTtl, Duration sessionMaxAge, Duration mfaChallengeTtl,
        int maxFailedAttempts, Duration lockDuration,
        Map<String, Client> clients) {

    /** @param scopes space-separated */
    public record Client(String secret, String scopes) {
    }
}
