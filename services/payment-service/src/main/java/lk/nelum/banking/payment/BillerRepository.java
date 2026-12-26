package lk.nelum.banking.payment;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface BillerRepository extends JpaRepository<Biller, String> {

    List<Biller> findAllByOrderByName();
}
