package lk.nelum.banking.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.payment.client.CeftsGateway;
import lk.nelum.banking.payment.client.LedgerClient;
import lk.nelum.banking.payment.client.LedgerClient.Line;
import lk.nelum.banking.payment.model.Payment;
import lk.nelum.banking.payment.model.Payment.Status;
import lk.nelum.banking.payment.model.Payment.Type;
import lk.nelum.banking.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentProcessorTest {

    @Mock
    PaymentRepository payments;
    @Mock
    PaymentStore store;
    @Mock
    LedgerClient ledger;
    @Mock
    CeftsGateway cefts;
    @InjectMocks
    PaymentProcessor processor;
    @Captor
    ArgumentCaptor<List<Line>> lines;

    @BeforeEach
    void ledgerAccepts() {
        lenient().when(ledger.post(anyString(), anyList())).thenReturn(Optional.empty());
    }

    @Test
    void internalTransferCompletesWithoutTheNetwork() {
        Payment p = given(Type.INTERNAL, Status.PROCESSING, "0");
        processor.process(p.getId());

        verify(store).complete(p.getId(), Status.PROCESSING, null);
        verify(cefts, never()).submit(any());
    }

    @Test
    void refusedDebitFailsThePayment() {
        Payment p = given(Type.CEFTS, Status.PROCESSING, "25");
        when(ledger.post(anyString(), anyList())).thenReturn(Optional.of("INSUFFICIENT_FUNDS"));
        processor.process(p.getId());

        verify(store).fail(p.getId(), Status.PROCESSING, "INSUFFICIENT_FUNDS");
        verify(cefts, never()).submit(any());
    }

    @Test
    void networkRefusalReturnsAmountAndFee() {
        Payment p = given(Type.CEFTS, Status.PROCESSING, "25");
        when(cefts.submit(any())).thenReturn(CeftsGateway.Outcome.rejected("BENEFICIARY_ACCOUNT_INVALID"));
        processor.process(p.getId());

        verify(ledger).post(eq("REV-" + p.getId()), lines.capture());
        assertThat(lines.getValue()).filteredOn(l -> l.direction().equals("CREDIT"))
                .allMatch(l -> l.accountNumber().equals("100010001001"))
                .extracting(Line::amount).containsExactly(new BigDecimal("1000.00"), new BigDecimal("25"));
        verify(store).fail(p.getId(), Status.DEBITED, "BENEFICIARY_ACCOUNT_INVALID");
    }

    @Test
    void networkTimeoutIsNeitherSuccessNorFailure() {
        Payment p = given(Type.CEFTS, Status.PROCESSING, "25");
        when(cefts.submit(any())).thenThrow(new IllegalStateException("timeout"));

        assertThatThrownBy(() -> processor.process(p.getId())).hasMessage("timeout");
        verify(store).markDebited(p.getId());
        verify(store, never()).fail(any(), any(), any());
        verify(store, never()).complete(any(), any(), any());
    }

    @Test
    void resumingADebitedPaymentDoesNotDebitAgain() {
        Payment p = given(Type.CEFTS, Status.DEBITED, "25");
        when(cefts.submit(any())).thenReturn(CeftsGateway.Outcome.accepted("NET1"));
        processor.process(p.getId());

        verify(ledger, never()).post(startsWith("PAY-"), anyList());
        verify(store).complete(p.getId(), Status.DEBITED, "NET1");
    }

    private Payment given(Type type, Status status, String fee) {
        Payment p = new Payment(new Payment.Order(UUID.randomUUID(), type, "100010001001", "104200001234", "7278",
                "S. FERNANDO", null, new BigDecimal("1000.00"), new BigDecimal(fee), null), "key", Instant.now());
        p.moveTo(status, Instant.now());
        when(payments.findById(p.getId())).thenReturn(Optional.of(p));
        return p;
    }
}
