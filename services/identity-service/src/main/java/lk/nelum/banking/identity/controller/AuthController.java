package lk.nelum.banking.identity.controller;

import jakarta.validation.Valid;
import java.util.Map;
import lk.nelum.banking.identity.dto.ChallengeResponse;
import lk.nelum.banking.identity.dto.LoginRequest;
import lk.nelum.banking.identity.dto.MfaRequest;
import lk.nelum.banking.identity.dto.RefreshRequest;
import lk.nelum.banking.identity.dto.SessionResponse;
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

    @GetMapping("/encryption-key")
    Map<String, Object> encryptionKey() {
        return keys.credential().toPublicJWK().toJSONObject();
    }

    @PostMapping("/login")
    ChallengeResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.startLogin(request.username(), request.credential());
    }

    @PostMapping("/mfa")
    SessionResponse mfa(@Valid @RequestBody MfaRequest request) {
        return auth.completeLogin(request.challengeId(), request.code());
    }

    @PostMapping("/refresh")
    SessionResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest request) {
        auth.logout(request.refreshToken());
    }
}
