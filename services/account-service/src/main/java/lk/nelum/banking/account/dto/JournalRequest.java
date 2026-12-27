package lk.nelum.banking.account.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lk.nelum.banking.account.model.Direction;

public record JournalRequest(
        @NotBlank @Size(max = 64) String reference,
        @NotNull @Size(min = 2, max = 20) List<@Valid Line> lines) {

    public record Line(
            @NotBlank String accountNumber,
            @NotNull Direction direction,
            @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 140) String description) {
    }
}
