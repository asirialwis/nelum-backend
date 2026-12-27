package lk.nelum.banking.account.dto;

import java.util.UUID;
import lk.nelum.banking.account.model.Account;

/** What other services may know about an account. Never the balance. */
public record AccountSummaryResponse(String accountNumber, UUID customerId, String holderName, boolean active,
        String currency) {

    public static AccountSummaryResponse of(Account a) {
        return new AccountSummaryResponse(a.getAccountNumber(), a.getCustomerId(), a.getHolderName(),
                a.getStatus() == Account.Status.ACTIVE, a.getCurrency());
    }
}
