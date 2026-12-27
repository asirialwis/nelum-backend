package lk.nelum.banking.payment.dto;

import lk.nelum.banking.payment.model.Bank;

public record BankResponse(String code, String name) {

    public static BankResponse of(Bank b) {
        return new BankResponse(b.getCode(), b.getName());
    }
}
