package lk.nelum.banking.account;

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

    Journal(String reference, String requestHash, Instant postedAt) {
        this.id = UUID.randomUUID();
        this.reference = reference;
        this.requestHash = requestHash;
        this.postedAt = postedAt;
    }

    UUID getId() {
        return id;
    }

    String getRequestHash() {
        return requestHash;
    }

    Instant getPostedAt() {
        return postedAt;
    }
}
