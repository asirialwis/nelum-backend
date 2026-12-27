package lk.nelum.banking.account.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.account.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    List<Account> findByCustomerIdOrderByAccountNumber(UUID customerId);

    Optional<Account> findByIdAndCustomerId(UUID id, UUID customerId);

    Optional<Account> findByAccountNumber(String accountNumber);

    /** Internal accounts are left out: they keep no balance, so there is nothing to protect. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Account a
            where a.accountNumber = :accountNumber
            and a.type <> lk.nelum.banking.account.model.Account.Type.INTERNAL""")
    Optional<Account> lockCustomerAccount(String accountNumber);
}
