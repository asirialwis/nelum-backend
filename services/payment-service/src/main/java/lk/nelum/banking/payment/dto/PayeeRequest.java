package lk.nelum.banking.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param code one-time code */
public record PayeeRequest(
        @NotBlank @Size(max = 40) String nickname,
        @NotNull @Pattern(regexp = "\\d{4}") String bankCode,
        @NotNull @Pattern(regexp = "\\d{6,20}", message = "must be 6 to 20 digits") String accountNumber,
        @NotBlank @Size(max = 80) String accountName,
        @NotNull @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String code) {
}
