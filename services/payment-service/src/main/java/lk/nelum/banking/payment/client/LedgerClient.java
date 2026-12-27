package lk.nelum.banking.payment.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.payment.config.PaymentProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Calls account-service. Any exception means "outcome unknown": repeat the call with the same reference. */
@Component
public class LedgerClient {

    public record AccountSummary(String accountNumber, UUID customerId, String holderName, boolean active,
            String currency) {
    }

    public record Line(String accountNumber, String direction, BigDecimal amount, String description) {
    }

    private record Journal(String reference, List<Line> lines) {
    }

    private final RestClient client;

    public LedgerClient(@Qualifier("serviceClient") RestClient client, PaymentProperties properties) {
        this.client = client.mutate().baseUrl(properties.accountUrl()).build();
    }

    public Optional<AccountSummary> find(String accountNumber) {
        try {
            return Optional.ofNullable(client.get().uri("/internal/v1/accounts/{number}", accountNumber)
                    .retrieve().body(AccountSummary.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    /** @return empty when posted, or the business reason the ledger refused */
    public Optional<String> post(String reference, List<Line> lines) {
        try {
            client.post().uri("/internal/v1/journals").body(new Journal(reference, lines))
                    .retrieve().toBodilessEntity();
            return Optional.empty();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.UNPROCESSABLE_CONTENT) {
                throw e;
            }
            ProblemDetail problem = e.getResponseBodyAs(ProblemDetail.class);
            Object code = problem == null || problem.getProperties() == null
                    ? null : problem.getProperties().get("code");
            return Optional.of(code == null ? "REJECTED" : code.toString());
        }
    }
}
