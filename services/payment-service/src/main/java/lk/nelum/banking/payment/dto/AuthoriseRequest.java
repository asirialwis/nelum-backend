package lk.nelum.banking.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AuthoriseRequest(@NotNull @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String code) {
}
