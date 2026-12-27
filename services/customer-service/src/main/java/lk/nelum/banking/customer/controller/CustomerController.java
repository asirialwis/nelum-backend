package lk.nelum.banking.customer.controller;

import jakarta.validation.Valid;
import lk.nelum.banking.customer.dto.AddressRequest;
import lk.nelum.banking.customer.dto.ProfileResponse;
import lk.nelum.banking.customer.service.CustomerService;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers/me")
class CustomerController {

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @GetMapping
    ProfileResponse profile(@AuthenticationPrincipal Jwt jwt) {
        return ProfileResponse.of(customers.find(CurrentCustomer.from(jwt).customerId()));
    }

    @PutMapping("/address")
    ProfileResponse changeAddress(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddressRequest request) {
        return ProfileResponse.of(
                customers.changeAddress(CurrentCustomer.from(jwt).customerId(), request.address()));
    }
}
