package lk.nelum.banking.identity.security;

import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.crypto.ECDHDecrypter;
import com.nimbusds.jwt.EncryptedJWT;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Opens the password that the browser encrypted (JWE, ECDH-ES + A256GCM).
 *
 * <p>TLS ends at the edge; this layer keeps the password unreadable to everything between the edge and
 * this service: load balancer, web tier, gateway, and their logs.
 */
@Component
public class CredentialDecryptor {

    private static final Duration MAX_AGE = Duration.ofMinutes(2);

    private final IdentityKeys keys;
    private final Clock clock;

    public CredentialDecryptor(IdentityKeys keys, Clock clock) {
        this.keys = keys;
        this.clock = clock;
    }

    public Optional<String> decrypt(String jwe) {
        try {
            EncryptedJWT token = EncryptedJWT.parse(jwe);
            if (!JWEAlgorithm.ECDH_ES.equals(token.getHeader().getAlgorithm())
                    || !EncryptionMethod.A256GCM.equals(token.getHeader().getEncryptionMethod())) {
                return Optional.empty();
            }
            token.decrypt(new ECDHDecrypter(keys.credential()));
            Date issued = token.getJWTClaimsSet().getIssueTime();
            Instant now = clock.instant();
            if (issued == null || Duration.between(issued.toInstant(), now).abs().compareTo(MAX_AGE) > 0) {
                return Optional.empty(); // a captured ciphertext must not stay usable
            }
            return Optional.ofNullable(token.getJWTClaimsSet().getStringClaim("password"));
        } catch (ParseException | JOSEException e) {
            return Optional.empty();
        }
    }
}
