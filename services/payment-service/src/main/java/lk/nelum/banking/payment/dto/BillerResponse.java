package lk.nelum.banking.payment.dto;

import lk.nelum.banking.payment.model.Biller;

public record BillerResponse(String code, String name, String category, String referenceLabel) {

    public static BillerResponse of(Biller b) {
        return new BillerResponse(b.getCode(), b.getName(), b.getCategory(), b.getReferenceLabel());
    }
}
