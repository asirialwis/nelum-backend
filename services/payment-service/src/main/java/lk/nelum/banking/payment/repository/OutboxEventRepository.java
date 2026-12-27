package lk.nelum.banking.payment.repository;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.model.OutboxEvent;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /** Two steps, because Oracle does not allow FOR UPDATE together with a row limit. */
    @Query("select e.id from OutboxEvent e where e.publishedAt is null order by e.createdAt")
    List<UUID> findUnpublishedIds(Limit limit);

    /** SKIP LOCKED (-2): several instances share the work instead of waiting for each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select e from OutboxEvent e where e.id in :ids and e.publishedAt is null order by e.createdAt")
    List<OutboxEvent> lockUnpublished(Collection<UUID> ids);
}
