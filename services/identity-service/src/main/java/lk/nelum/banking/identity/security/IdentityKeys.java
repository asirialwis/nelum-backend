package lk.nelum.banking.identity.security;

import com.nimbusds.jose.Algorithm;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import lk.nelum.banking.identity.config.IdentityProperties;
import org.springframework.stereotype.Component;

/** Two separate key pairs: one signs access tokens, the other receives encrypted passwords. */
@Component
public class IdentityKeys {

    private final ECKey signing;
    private final ECKey credential;

    public IdentityKeys(IdentityProperties p) {
        this.signing = load(p.jwtPrivateKey(), p.jwtPublicKey(), KeyUse.SIGNATURE, JWSAlgorithm.ES256);
        this.credential = load(p.credentialPrivateKey(), p.credentialPublicKey(), KeyUse.ENCRYPTION,
                JWEAlgorithm.ECDH_ES);
    }

    public ECKey signing() {
        return signing;
    }

    public ECKey credential() {
        return credential;
    }

    private static ECKey load(String privateKey, String publicKey, KeyUse use, Algorithm algorithm) {
        try {
            KeyFactory ec = KeyFactory.getInstance("EC");
            Base64.Decoder base64 = Base64.getDecoder();
            var pub = (ECPublicKey) ec.generatePublic(new X509EncodedKeySpec(base64.decode(publicKey)));
            var priv = (ECPrivateKey) ec.generatePrivate(new PKCS8EncodedKeySpec(base64.decode(privateKey)));
            return new ECKey.Builder(Curve.P_256, pub).privateKey(priv)
                    .keyUse(use).algorithm(algorithm).keyIDFromThumbprint().build();
        } catch (GeneralSecurityException | JOSEException e) {
            throw new IllegalStateException("Invalid " + use + " key pair", e);
        }
    }
}
