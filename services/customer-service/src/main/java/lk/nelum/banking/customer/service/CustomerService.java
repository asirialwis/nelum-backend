package lk.nelum.banking.customer.service;

import java.time.Clock;
import java.util.UUID;
import lk.nelum.banking.customer.model.Customer;
import lk.nelum.banking.customer.repository.CustomerRepository;
import lk.nelum.banking.platform.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customers;
    private final Clock clock;

    public CustomerService(CustomerRepository customers, Clock clock) {
        this.customers = customers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Customer find(UUID id) {
        return customers.findById(id).orElseThrow(() -> ApiException.notFound("Customer"));
    }

    @Transactional
    public Customer changeAddress(UUID id, String address) {
        Customer customer = find(id);
        customer.changeAddress(address.strip(), clock.instant());
        return customer;
    }
}
