package lk.nelum.banking.payment.repository;

import java.util.List;
import lk.nelum.banking.payment.model.Biller;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillerRepository extends JpaRepository<Biller, String> {

    List<Biller> findAllByOrderByName();
}
