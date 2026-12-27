package lk.nelum.banking.account.dto;

import java.util.List;
import lk.nelum.banking.account.model.LedgerEntry;
import org.springframework.data.domain.Slice;

/** @param nextBefore pass as {@code before} to get the next page; absent on the last one */
public record TransactionPageResponse(List<TransactionResponse> items, Long nextBefore) {

    public static TransactionPageResponse of(Slice<LedgerEntry> page) {
        List<TransactionResponse> items = page.stream().map(TransactionResponse::of).toList();
        return new TransactionPageResponse(items, page.hasNext() ? items.getLast().id() : null);
    }
}
