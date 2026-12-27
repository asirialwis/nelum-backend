package lk.nelum.banking.customer.seed;

import java.time.Clock;
import java.util.UUID;
import lk.nelum.banking.customer.model.Customer;
import lk.nelum.banking.customer.repository.CustomerRepository;
import lk.nelum.banking.platform.crypto.BlindIndex;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Invented people, {@code local} profile only. In code, not SQL, because the columns must be encrypted. */
@Component
@Profile("local")
class DemoCustomerSeeder implements ApplicationRunner {

    private final CustomerRepository customers;
    private final BlindIndex blindIndex;
    private final Clock clock;

    DemoCustomerSeeder(CustomerRepository customers, BlindIndex blindIndex, Clock clock) {
        this.customers = customers;
        this.blindIndex = blindIndex;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed("c0000000-0000-4000-8000-000000000001", "Nimal Demo Perera", "199000000001", "nimal@example.com",
                "+94700000001", "1 Example Road, Colombo 05");
        seed("c0000000-0000-4000-8000-000000000002", "Kavitha Demo Selvam", "199200000002", "kavitha@example.com",
                "+94700000002", "2 Example Street, Jaffna");
    }

    private void seed(String id, String name, String nic, String email, String phone, String address) {
        String nicIndex = blindIndex.of(nic, "customer.nic");
        if (!customers.existsByNicIndex(nicIndex)) {
            customers.save(new Customer(UUID.fromString(id), name, nic, nicIndex, email, phone, address,
                    Customer.KycStatus.VERIFIED, clock.instant()));
        }
    }
}
