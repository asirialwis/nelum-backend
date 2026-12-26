package lk.nelum.banking.payment;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface BankRepository extends JpaRepository<Bank, String> {

    List<Bank> findAllByOrderByName();
}
