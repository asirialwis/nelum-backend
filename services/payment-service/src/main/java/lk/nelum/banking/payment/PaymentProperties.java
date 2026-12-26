package lk.nelum.banking.payment;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("nelum.payment")
public record PaymentProperties(String identityUrl, String accountUrl, String ownBankCode,
        Duration authorisationWindow, BigDecimal dailyLimit, BigDecimal ceftsMaxAmount, BigDecimal ceftsFee) {
}
