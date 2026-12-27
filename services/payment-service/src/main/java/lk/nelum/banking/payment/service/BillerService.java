package lk.nelum.banking.payment.service;

import java.util.List;
import lk.nelum.banking.payment.model.Biller;
import lk.nelum.banking.payment.repository.BillerRepository;
import org.springframework.stereotype.Service;

@Service
public class BillerService {

    private final BillerRepository billers;

    public BillerService(BillerRepository billers) {
        this.billers = billers;
    }

    public List<Biller> findAll() {
        return billers.findAllByOrderByName();
    }
}
