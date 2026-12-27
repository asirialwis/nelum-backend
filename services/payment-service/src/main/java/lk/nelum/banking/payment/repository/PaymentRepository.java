package lk.nelum.banking.payment.repository;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.payment.model.Payment;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    List<Payment> findByCustomerIdAndStatusNotOrderByCreatedAtDesc(UUID customerId, Payment.Status hidden,
            Limit limit);

    Optional<Payment> findByIdAndCustomerId(UUID id, UUID customerId);

    Optional<Payment> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> lockById(UUID id);

    @Query("select p.id from Payment p where p.status in :statuses and p.updatedAt < :before order by p.updatedAt")
    List<UUID> findStuck(Collection<Payment.Status> statuses, Instant before, Limit limit);

    @Modifying
    @Query("""
            update Payment p set p.status = lk.nelum.banking.payment.model.Payment.Status.EXPIRED, p.updatedAt = :now
            where p.status = lk.nelum.banking.payment.model.Payment.Status.PENDING_AUTHORISATION
            and p.createdAt < :before""")
    int expireUnauthorised(Instant before, Instant now);

    /** The hint turns "row already exists" into a no-op, also when two transactions race to insert it. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT /*+ IGNORE_ROW_ON_DUPKEY_INDEX(daily_usage, pk_daily_usage) */
            INTO daily_usage (customer_id, usage_date, amount) VALUES (:customerId, :day, 0)""")
    void ensureUsageRow(String customerId, LocalDate day);

    /** Checks and reserves in one atomic statement. Returns 0 when the limit would be exceeded. */
    @Modifying
    @Query(nativeQuery = true, value = """
            UPDATE daily_usage SET amount = amount + :amount
            WHERE customer_id = :customerId AND usage_date = :day AND amount + :amount <= :limit""")
    int reserveLimit(String customerId, LocalDate day, BigDecimal amount, BigDecimal limit);

    @Modifying
    @Query(nativeQuery = true, value = """
            UPDATE daily_usage SET amount = amount - :amount WHERE customer_id = :customerId AND usage_date = :day""")
    void releaseLimit(String customerId, LocalDate day, BigDecimal amount);
}
