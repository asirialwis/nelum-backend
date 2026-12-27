package lk.nelum.banking.payment.controller;

import java.util.List;
import lk.nelum.banking.payment.dto.BillerResponse;
import lk.nelum.banking.payment.service.BillerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/billers")
class BillerController {

    private final BillerService billers;

    BillerController(BillerService billers) {
        this.billers = billers;
    }

    @GetMapping
    List<BillerResponse> list() {
        return billers.findAll().stream().map(BillerResponse::of).toList();
    }
}
