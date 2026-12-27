package lk.nelum.banking.account.model;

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

    public LedgerEntry(Journal journal, Account account, Direction direction, BigDecimal amount,
            BigDecimal balanceAfter, String description) {
        this.journalId = journal.getId();
        this.accountId = account.getId();
        this.direction = direction;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.description = description;
        this.postedAt = journal.getPostedAt();
    }

    public Long getId() {
        return id;
    }

    public Direction getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public String getDescription() {
        return description;
    }

    public Instant getPostedAt() {
        return postedAt;
    }
}
