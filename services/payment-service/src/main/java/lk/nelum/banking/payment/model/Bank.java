package lk.nelum.banking.payment.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "banks")
public class Bank {

    @Id
    private String code;
    private String name;

    protected Bank() {
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }
}
