package lk.nelum.banking.identity.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record StepUpRequest(@NotNull UUID userId, @NotNull @Pattern(regexp = "\\d{6}") String code) {
}
