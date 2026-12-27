package lk.nelum.banking.payment.controller;

import java.util.List;
import lk.nelum.banking.payment.dto.BankResponse;
import lk.nelum.banking.payment.service.BankService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/banks")
class BankController {

    private final BankService banks;

    BankController(BankService banks) {
        this.banks = banks;
    }

    @GetMapping
    List<BankResponse> list() {
        return banks.findAll().stream().map(BankResponse::of).toList();
    }
}
