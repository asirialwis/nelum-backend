package lk.nelum.banking.payment.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "billers")
public class Biller {

    @Id
    private String code;
    private String name;
    private String category;
    private String referenceLabel;
    private String referencePattern;

    protected Biller() {
    }

    public boolean accepts(String reference) {
        return reference.matches(referencePattern);
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public String getReferenceLabel() {
        return referenceLabel;
    }
}
