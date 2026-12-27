package lk.nelum.banking.identity.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.UUID;
import lk.nelum.banking.identity.security.IdentityKeys;
import lk.nelum.banking.identity.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthService auth;
    private final IdentityKeys keys;

    AuthController(AuthService auth, IdentityKeys keys) {
        this.auth = auth;
        this.keys = keys;
    }

    /** @param credential compact JWE made with the key from {@code /encryption-key} */
    record LoginRequest(@NotBlank @Size(max = 64) String username, @NotBlank @Size(max = 2048) String credential) {
    }

    record MfaRequest(@NotNull UUID challengeId, @NotNull @Pattern(regexp = "\\d{6}") String code) {
    }

    record RefreshRequest(@NotBlank @Size(max = 128) String refreshToken) {
    }

    @GetMapping("/encryption-key")
    Map<String, Object> encryptionKey() {
        return keys.credential().toPublicJWK().toJSONObject();
    }

    @PostMapping("/login")
    AuthService.Challenge login(@Valid @RequestBody LoginRequest request) {
        return auth.startLogin(request.username(), request.credential());
    }

    @PostMapping("/mfa")
    AuthService.Session mfa(@Valid @RequestBody MfaRequest request) {
        return auth.completeLogin(request.challengeId(), request.code());
    }

    @PostMapping("/refresh")
    AuthService.Session refresh(@Valid @RequestBody RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest request) {
        auth.logout(request.refreshToken());
    }
}
