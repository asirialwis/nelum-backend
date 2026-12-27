package lk.nelum.banking.identity.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import lk.nelum.banking.identity.config.IdentityProperties;
import lk.nelum.banking.identity.model.User;
import lk.nelum.banking.platform.web.ResourceServerAutoConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Signs short-lived access tokens (ES256). Services verify them with the public key from the JWKS endpoint. */
@Component
public class TokenIssuer {

    private final IdentityKeys keys;
    private final IdentityProperties properties;
    private final Clock clock;
    private final String issuer;

    public TokenIssuer(IdentityKeys keys, IdentityProperties properties, Clock clock,
            @Value("${nelum.security.issuer}") String issuer) {
        this.keys = keys;
        this.properties = properties;
        this.clock = clock;
        this.issuer = issuer;
    }

    public String forCustomer(User user, UUID sessionId) {
        return sign(claims(user.getId().toString(), "customer")
                .claim("cid", user.getCustomerId().toString())
                .claim("sid", sessionId.toString()));
    }

    public String forService(String clientId, String scopes) {
        return sign(claims(clientId, scopes));
    }

    public long expiresInSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }

    private JWTClaimsSet.Builder claims(String subject, String scope) {
        Instant now = clock.instant();
        return new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(ResourceServerAutoConfiguration.AUDIENCE)
                .subject(subject)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(properties.accessTokenTtl())))
                .claim("scope", scope);
    }

    private String sign(JWTClaimsSet.Builder claims) {
        try {
            var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(keys.signing().getKeyID()).build(),
                    claims.build());
            jwt.sign(new ECDSASigner(keys.signing()));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not sign token", e);
        }
    }
}
