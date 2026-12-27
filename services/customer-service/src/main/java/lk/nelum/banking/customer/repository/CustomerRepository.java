package lk.nelum.banking.customer.repository;

import java.util.UUID;
import lk.nelum.banking.customer.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /** The NIC itself is encrypted differently every time, so lookups go through its blind index. */
    boolean existsByNicIndex(String nicIndex);
}
