package lk.nelum.banking.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record BillRequest(
        @NotNull @Pattern(regexp = "\\d{6,20}") String sourceAccount,
        @NotBlank @Size(max = 20) String billerCode,
        @NotBlank @Size(max = 40) String reference,
        @NotNull @DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount) {
}
