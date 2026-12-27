package lk.nelum.banking.account.dto;

import java.math.BigDecimal;
import java.time.Instant;
import lk.nelum.banking.account.model.Direction;
import lk.nelum.banking.account.model.LedgerEntry;

public record TransactionResponse(long id, Direction direction, BigDecimal amount, BigDecimal balanceAfter,
        String description, Instant postedAt) {

    static TransactionResponse of(LedgerEntry e) {
        return new TransactionResponse(e.getId(), e.getDirection(), e.getAmount(), e.getBalanceAfter(),
                e.getDescription(), e.getPostedAt());
    }
}
