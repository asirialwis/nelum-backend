package lk.nelum.banking.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private UUID journalId;
    private UUID accountId;
    @Enumerated(EnumType.STRING)
    private Direction direction;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String description;
    private Instant postedAt;

    protected LedgerEntry() {
    }

    LedgerEntry(Journal journal, Account account, Direction direction, BigDecimal amount, BigDecimal balanceAfter,
            String description) {
        this.journalId = journal.getId();
        this.accountId = account.getId();
        this.direction = direction;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.description = description;
        this.postedAt = journal.getPostedAt();
    }

    Long getId() {
        return id;
    }

    Direction getDirection() {
        return direction;
    }

    BigDecimal getAmount() {
        return amount;
    }

    BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    String getDescription() {
        return description;
    }

    Instant getPostedAt() {
        return postedAt;
    }
}
