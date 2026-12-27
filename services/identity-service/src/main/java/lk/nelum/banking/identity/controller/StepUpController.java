package lk.nelum.banking.identity.controller;

import jakarta.validation.Valid;
import lk.nelum.banking.identity.dto.StepUpRequest;
import lk.nelum.banking.identity.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StepUpController {

    private final AuthService auth;

    StepUpController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/internal/v1/step-up")
    @PreAuthorize("hasAuthority('SCOPE_stepup.verify')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@Valid @RequestBody StepUpRequest request) {
        auth.verifyStepUp(request.userId(), request.code());
    }
}
