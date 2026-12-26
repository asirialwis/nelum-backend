package lk.nelum.banking.platform.web;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** The signed-in customer. Always built from the verified token, never from request parameters. */
public record CurrentCustomer(UUID userId, UUID customerId) {

    public static CurrentCustomer from(Jwt jwt) {
        return new CurrentCustomer(UUID.fromString(jwt.getSubject()), UUID.fromString(jwt.getClaimAsString("cid")));
    }
}
