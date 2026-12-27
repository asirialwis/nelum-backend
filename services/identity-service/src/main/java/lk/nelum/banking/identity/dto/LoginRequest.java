package lk.nelum.banking.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param credential compact JWE made with the key from {@code /encryption-key} */
public record LoginRequest(@NotBlank @Size(max = 64) String username, @NotBlank @Size(max = 2048) String credential) {
}
