package lk.nelum.banking.account.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One balanced movement of money. {@code reference} is chosen by the caller and makes posting idempotent. */
@Entity
@Table(name = "journals")
public class Journal {

    @Id
    private UUID id;
    private String reference;
    private String requestHash;
    private Instant postedAt;

    protected Journal() {
    }

    public Journal(String reference, String requestHash, Instant postedAt) {
        this.id = UUID.randomUUID();
        this.reference = reference;
        this.requestHash = requestHash;
        this.postedAt = postedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public Instant getPostedAt() {
        return postedAt;
    }
}
