package lk.nelum.banking.payment.repository;

import java.util.List;
import lk.nelum.banking.payment.model.Bank;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankRepository extends JpaRepository<Bank, String> {

    List<Bank> findAllByOrderByName();
}
