package lk.nelum.banking.payment.service;

import java.util.List;
import lk.nelum.banking.payment.model.Bank;
import lk.nelum.banking.payment.repository.BankRepository;
import org.springframework.stereotype.Service;

@Service
public class BankService {

    private final BankRepository banks;

    public BankService(BankRepository banks) {
        this.banks = banks;
    }

    public List<Bank> findAll() {
        return banks.findAllByOrderByName();
    }
}
