package lk.nelum.banking.payment.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Account numbers ending in 0000 are refused. Those ending in 9999 do not answer the first time, so you can
 * watch {@code PaymentRecovery} finish the payment about a minute later.
 */
@Component
@Profile("local")
public class SimulatedCeftsGateway implements CeftsGateway {

    private final Set<String> timedOutOnce = ConcurrentHashMap.newKeySet();

    @Override
    public Outcome submit(Instruction instruction) {
        if (instruction.accountNumber().endsWith("0000")) {
            return Outcome.rejected("BENEFICIARY_ACCOUNT_INVALID");
        }
        if (instruction.accountNumber().endsWith("9999") && timedOutOnce.add(instruction.reference())) {
            throw new IllegalStateException("Simulated CEFTS timeout");
        }
        return Outcome.accepted("SIM" + instruction.reference().replace("-", "").substring(0, 12).toUpperCase());
    }
}
