package lk.nelum.banking.payment.client;

import java.util.Map;
import java.util.UUID;
import lk.nelum.banking.payment.config.PaymentProperties;
import lk.nelum.banking.platform.web.ApiException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Asks identity-service whether a fresh one-time code is right before anything sensitive happens. */
@Component
public class StepUpClient {

    private final RestClient client;

    public StepUpClient(@Qualifier("serviceClient") RestClient client, PaymentProperties properties) {
        this.client = client.mutate().baseUrl(properties.identityUrl()).build();
    }

    public void verify(UUID userId, String code) {
        try {
            client.post().uri("/internal/v1/step-up").body(Map.of("userId", userId, "code", code))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.UNPROCESSABLE_CONTENT) {
                throw ApiException.rejected("INVALID_OTP",
                        "That code is not valid. Wait for a new code and try again");
            }
            throw e;
        }
    }
}
