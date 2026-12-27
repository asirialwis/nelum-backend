package lk.nelum.banking.account.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lk.nelum.banking.account.model.Account;

public record AccountResponse(UUID id, String accountNumber, String productName, Account.Type type,
        Account.Status status, String currency, BigDecimal balance) {

    public static AccountResponse of(Account a) {
        return new AccountResponse(a.getId(), a.getAccountNumber(), a.getProductName(), a.getType(), a.getStatus(),
                a.getCurrency(), a.getBalance());
    }
}
