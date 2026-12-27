package lk.nelum.banking.payment.client;

import java.math.BigDecimal;

/**
 * Port to the interbank network. {@link SimulatedCeftsGateway} stands in for it; the real adapter (ISO 8583
 * or ISO 20022 through LankaPay) implements this same interface.
 *
 * <p>Implementations must be idempotent on {@code reference}, because recovery repeats unanswered calls.
 */
public interface CeftsGateway {

    record Instruction(String reference, String bankCode, String accountNumber, String accountName,
            BigDecimal amount) {
    }

    /** Exactly one of the two is set. An exception means "no answer", which is not a refusal. */
    record Outcome(String networkReference, String rejectionCode) {

        public static Outcome accepted(String networkReference) {
            return new Outcome(networkReference, null);
        }

        public static Outcome rejected(String code) {
            return new Outcome(null, code);
        }

        public boolean isAccepted() {
            return rejectionCode == null;
        }
    }

    Outcome submit(Instruction instruction);
}
