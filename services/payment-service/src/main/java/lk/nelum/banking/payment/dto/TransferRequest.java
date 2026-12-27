package lk.nelum.banking.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record TransferRequest(
        @NotNull @Pattern(regexp = "\\d{6,20}") String sourceAccount,
        @NotNull @Pattern(regexp = "\\d{4}") String bankCode,
        @NotNull @Pattern(regexp = "\\d{6,20}", message = "must be 6 to 20 digits") String accountNumber,
        @Size(max = 80) String accountName,
        @NotNull @DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @Size(max = 40) @Pattern(regexp = "[\\p{L}\\p{M}\\p{N} .,/&()'-]*", message = "has unsupported characters")
        String note) {
}
