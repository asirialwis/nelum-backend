package lk.nelum.banking.payment.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.payment.client.CeftsGateway;
import lk.nelum.banking.payment.client.LedgerClient;
import lk.nelum.banking.payment.client.LedgerClient.Line;
import lk.nelum.banking.payment.model.Payment;
import lk.nelum.banking.payment.model.Payment.Status;
import lk.nelum.banking.payment.repository.PaymentRepository;
import org.springframework.stereotype.Component;

/**
 * Takes an authorised payment to its final state (a saga with compensation).
 *
 * <p>Safe to run again from any point: ledger postings and network submissions are idempotent on
 * references derived from the payment id, and state changes ignore payments that already moved on.
 * An exception leaves the payment where it is, for {@code PaymentRecovery} to pick up. It is never treated
 * as a failure: after a timeout the money may well have moved.
 */
@Component
public class PaymentProcessor {

    private static final String CEFTS_CLEARING = "GL-CEFTS-CLEARING";
    private static final String FEE_INCOME = "GL-FEE-INCOME";
    private static final String BILLER_SETTLEMENT = "GL-BILLER-SETTLEMENT";

    private final PaymentRepository payments;
    private final PaymentStore store;
    private final LedgerClient ledger;
    private final CeftsGateway cefts;

    public PaymentProcessor(PaymentRepository payments, PaymentStore store, LedgerClient ledger,
            CeftsGateway cefts) {
        this.payments = payments;
        this.store = store;
        this.ledger = ledger;
        this.cefts = cefts;
    }

    public void process(UUID id) {
        Payment payment = payments.findById(id).orElseThrow();
        Status status = payment.getStatus();

        if (status == Status.PROCESSING) {
            Optional<String> refused = ledger.post("PAY-" + id, lines(payment, false));
            if (refused.isPresent()) {
                store.fail(id, Status.PROCESSING, refused.get());
                return;
            }
            if (payment.getType() != Payment.Type.CEFTS) {
                store.complete(id, Status.PROCESSING, null);
                return;
            }
            store.markDebited(id);
            status = Status.DEBITED;
        }

        if (status == Status.DEBITED) {
            CeftsGateway.Outcome outcome = cefts.submit(new CeftsGateway.Instruction(id.toString(),
                    payment.getDestinationBank(), payment.getDestinationAccount(), payment.getDestinationName(),
                    payment.getAmount()));
            if (outcome.isAccepted()) {
                store.complete(id, Status.DEBITED, outcome.networkReference());
                return;
            }
            ledger.post("REV-" + id, lines(payment, true)).ifPresent(reason -> {
                throw new IllegalStateException("Reversal of payment " + id + " refused: " + reason);
            });
            store.fail(id, Status.DEBITED, outcome.rejectionCode());
        }
    }

    private static List<Line> lines(Payment p, boolean reversal) {
        String out = reversal ? "CREDIT" : "DEBIT";
        String in = reversal ? "DEBIT" : "CREDIT";
        String prefix = reversal ? "Returned: " : "";
        String counterparty = switch (p.getType()) {
            case OWN_ACCOUNT, INTERNAL -> p.getDestinationAccount();
            case CEFTS -> CEFTS_CLEARING;
            case BILL -> BILLER_SETTLEMENT;
        };
        String note = p.getNote() == null ? "" : " - " + p.getNote();
        boolean bill = p.getType() == Payment.Type.BILL;

        List<Line> lines = new ArrayList<>();
        lines.add(new Line(p.getSourceAccount(), out, p.getAmount(),
                prefix + (bill ? "Bill payment, " : "Transfer to ") + p.getDestinationName() + note));
        lines.add(new Line(counterparty, in, p.getAmount(),
                prefix + "Transfer from " + p.getSourceAccount() + note));
        if (p.getFee().signum() > 0) {
            lines.add(new Line(p.getSourceAccount(), out, p.getFee(), prefix + "CEFTS fee"));
            lines.add(new Line(FEE_INCOME, in, p.getFee(), prefix + "CEFTS fee, payment " + p.getId()));
        }
        return lines;
    }
}
