package lk.nelum.banking.identity.controller;

import com.nimbusds.jose.jwk.JWKSet;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import lk.nelum.banking.identity.config.IdentityProperties;
import lk.nelum.banking.identity.security.IdentityKeys;
import lk.nelum.banking.identity.security.TokenIssuer;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public signing keys, and the OAuth 2.0 client-credentials grant that services use to call each other. */
@RestController
class TokenController {

    private final IdentityKeys keys;
    private final IdentityProperties properties;
    private final TokenIssuer tokens;

    TokenController(IdentityKeys keys, IdentityProperties properties, TokenIssuer tokens) {
        this.keys = keys;
        this.properties = properties;
        this.tokens = tokens;
    }

    @GetMapping("/.well-known/jwks.json")
    Map<String, Object> jwks() {
        return new JWKSet(keys.signing()).toJSONObject(true); // true = public parts only
    }

    @PostMapping("/oauth2/token")
    ResponseEntity<Map<String, Object>> token(@RequestParam("grant_type") String grantType,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        if (!"client_credentials".equals(grantType)) {
            return ResponseEntity.badRequest().body(Map.of("error", "unsupported_grant_type"));
        }
        for (var entry : properties.clients().entrySet()) {
            String expected = "Basic " + HttpHeaders.encodeBasicAuth(
                    entry.getKey(), entry.getValue().secret(), StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    authorization.getBytes(StandardCharsets.UTF_8))) {
                return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of(
                        "access_token", tokens.forService(entry.getKey(), entry.getValue().scopes()),
                        "token_type", "Bearer",
                        "expires_in", tokens.expiresInSeconds()));
            }
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "invalid_client"));
    }
}
