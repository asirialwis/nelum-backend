package lk.nelum.banking.payment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.payment.model.Payee;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PayeeRepository extends JpaRepository<Payee, UUID> {

    List<Payee> findByCustomerIdOrderByNickname(UUID customerId);

    Optional<Payee> findByIdAndCustomerId(UUID id, UUID customerId);

    boolean existsByCustomerIdAndBankCodeAndAccountNumber(UUID customerId, String bankCode, String accountNumber);
}
