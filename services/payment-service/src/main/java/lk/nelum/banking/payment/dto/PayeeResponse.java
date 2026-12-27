package lk.nelum.banking.payment.dto;

import java.util.UUID;
import lk.nelum.banking.payment.model.Payee;

public record PayeeResponse(UUID id, String nickname, String bankCode, String accountNumber, String accountName) {

    public static PayeeResponse of(Payee p) {
        return new PayeeResponse(p.getId(), p.getNickname(), p.getBankCode(), p.getAccountNumber(),
                p.getAccountName());
    }
}
