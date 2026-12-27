package lk.nelum.banking.account.service;

import static lk.nelum.banking.account.model.Direction.CREDIT;
import static lk.nelum.banking.account.model.Direction.DEBIT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import lk.nelum.banking.account.dto.JournalRequest;
import lk.nelum.banking.account.dto.JournalRequest.Line;
import lk.nelum.banking.account.model.Account;
import lk.nelum.banking.account.repository.AccountRepository;
import lk.nelum.banking.platform.web.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

/** Runs against a real Oracle: row locks and constraints are the point, and an in-memory database has others. */
@SpringBootTest(properties = "ACCOUNT_DB_PASSWORD=unused")
@AutoConfigureMockMvc
@Testcontainers
class LedgerIT {

    @Container
    @ServiceConnection
    static final OracleContainer ORACLE = new OracleContainer("gvenzl/oracle-free:23-slim");

    @Autowired
    LedgerService ledger;
    @Autowired
    AccountRepository accounts;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MockMvc mvc;

    private Account from;
    private Account to;

    @BeforeEach
    void openAccounts() {
        from = accounts.save(account("1000.00"));
        to = accounts.save(account("1000.00"));
    }

    @Test
    void movesMoneyAndRecordsBothSides() {
        ledger.post(transfer("250.50", from, to));

        assertThat(balance(from)).isEqualByComparingTo("749.50");
        assertThat(balance(to)).isEqualByComparingTo("1250.50");
    }

    @Test
    void repeatingAReferenceMovesMoneyOnce() {
        JournalRequest request = transfer("100.00", from, to);

        assertThat(ledger.post(request)).isEqualTo(ledger.post(request));
        assertThat(balance(from)).isEqualByComparingTo("900.00");
    }

    @Test
    void aReferenceCannotBeReusedForSomethingElse() {
        JournalRequest first = transfer("100.00", from, to);
        ledger.post(first);

        assertThatThrownBy(() -> ledger.post(
                new JournalRequest(first.reference(), transfer("999.00", from, to).lines())))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("REFERENCE_REUSED"));
    }

    @Test
    void rejectsUnbalancedJournals() {
        var request = new JournalRequest("X", List.of(
                new Line(from.getAccountNumber(), DEBIT, new BigDecimal("10"), "out"),
                new Line(to.getAccountNumber(), CREDIT, new BigDecimal("11"), "in")));
        assertThatThrownBy(() -> ledger.post(request))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("UNBALANCED_JOURNAL"));
    }

    @Test
    void parallelDebitsNeverOverdraw() throws Exception {
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            attempts.add(() -> tryPost(transfer("100.00", from, to)));
        }

        assertThat(run(attempts)).isEqualTo(10); // 1000 / 100
        assertThat(balance(from)).isEqualByComparingTo("0.00");
        assertThat(balance(to)).isEqualByComparingTo("2000.00");
    }

    @Test
    void oppositeTransfersDoNotDeadlock() throws Exception {
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            attempts.add(() -> tryPost(transfer("10.00", from, to)));
            attempts.add(() -> tryPost(transfer("10.00", to, from)));
        }

        assertThat(run(attempts)).isEqualTo(20);
        assertThat(balance(from)).isEqualByComparingTo("1000.00");
    }

    @Test
    void theSameReferenceInParallelPostsOnce() throws Exception {
        JournalRequest request = transfer("100.00", from, to);
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            attempts.add(() -> tryPost(request));
        }

        assertThat(run(attempts)).isEqualTo(8);
        assertThat(balance(from)).isEqualByComparingTo("900.00");
    }

    @Test
    void ledgerEntriesCannotBeChanged() {
        ledger.post(transfer("1.00", from, to));
        assertThatThrownBy(() -> jdbc.update("UPDATE ledger_entries SET amount = 5"))
                .hasStackTraceContaining("append-only");
    }

    @Test
    void customersSeeOnlyTheirOwnAccounts() throws Exception {
        mvc.perform(get("/api/v1/accounts/{id}", from.getId()).with(customer(from.getCustomerId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(1000));
        mvc.perform(get("/api/v1/accounts/{id}", from.getId()).with(customer(to.getCustomerId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void internalEndpointsRefuseCustomerTokens() throws Exception {
        mvc.perform(get("/internal/v1/accounts/{n}", from.getAccountNumber()).with(customer(from.getCustomerId())))
                .andExpect(status().isForbidden());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor customer(UUID customerId) {
        return jwt().jwt(t -> t.subject(UUID.randomUUID().toString()).claim("cid", customerId.toString()))
                .authorities(new SimpleGrantedAuthority("SCOPE_customer"));
    }

    private boolean tryPost(JournalRequest request) {
        try {
            ledger.post(request);
            return true;
        } catch (ApiException e) {
            assertThat(e.code()).isEqualTo("INSUFFICIENT_FUNDS");
            return false;
        }
    }

    private static long run(List<Callable<Boolean>> attempts) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            long succeeded = 0;
            for (Future<Boolean> result : executor.invokeAll(attempts)) {
                succeeded += result.get() ? 1 : 0;
            }
            return succeeded;
        }
    }

    private BigDecimal balance(Account account) {
        return accounts.findById(account.getId()).orElseThrow().getBalance();
    }

    private static JournalRequest transfer(String amount, Account from, Account to) {
        BigDecimal value = new BigDecimal(amount);
        return new JournalRequest(UUID.randomUUID().toString(), List.of(
                new Line(from.getAccountNumber(), DEBIT, value, "out"),
                new Line(to.getAccountNumber(), CREDIT, value, "in")));
    }

    private static Account account(String balance) {
        String number = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        return new Account(number, UUID.randomUUID(), "TEST", "Test", Account.Type.SAVINGS, new BigDecimal(balance),
                Instant.now());
    }
}
