package lk.nelum.banking.customer.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import lk.nelum.banking.customer.model.Customer;
import lk.nelum.banking.customer.repository.CustomerRepository;
import lk.nelum.banking.customer.util.Masking;
import lk.nelum.banking.platform.web.ApiException;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers/me")
class CustomerController {

    private final CustomerRepository customers;
    private final Clock clock;

    CustomerController(CustomerRepository customers, Clock clock) {
        this.customers = customers;
        this.clock = clock;
    }

    record Profile(String fullName, String nic, String email, String phone, String address,
            Customer.KycStatus kycStatus) {

        static Profile of(Customer c) {
            return new Profile(c.getFullName(), Masking.keepLast(c.getNic(), 4), Masking.email(c.getEmail()),
                    Masking.keepLast(c.getPhone(), 3), c.getAddress(), c.getKycStatus());
        }
    }

    record AddressRequest(@NotBlank @Size(max = 250) String address) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Profile profile(@AuthenticationPrincipal Jwt jwt) {
        return Profile.of(find(jwt));
    }

    @PutMapping("/address")
    @Transactional
    public Profile changeAddress(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddressRequest request) {
        Customer customer = find(jwt);
        customer.changeAddress(request.address().strip(), clock.instant());
        return Profile.of(customer);
    }

    private Customer find(Jwt jwt) {
        return customers.findById(CurrentCustomer.from(jwt).customerId())
                .orElseThrow(() -> ApiException.notFound("Customer"));
    }
}
