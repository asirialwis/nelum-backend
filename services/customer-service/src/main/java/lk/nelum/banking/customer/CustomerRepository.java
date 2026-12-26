package lk.nelum.banking.customer;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /** The NIC itself is encrypted differently every time, so lookups go through its blind index. */
    boolean existsByNicIndex(String nicIndex);
}
