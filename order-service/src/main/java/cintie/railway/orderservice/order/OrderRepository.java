package cintie.railway.orderservice.order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<PurchaseOrder, UUID>, JpaSpecificationExecutor<PurchaseOrder> {

    /** SELECT ... FOR UPDATE: события одного заказа обрабатываются строго по очереди. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PurchaseOrder o WHERE o.id = :id")
    Optional<PurchaseOrder> findForUpdate(@Param("id") UUID id);

    @Query("SELECT o.id FROM PurchaseOrder o WHERE o.status = :status AND o.expiresAt < :now ORDER BY o.expiresAt")
    List<UUID> findExpiredIds(@Param("status") OrderStatus status, @Param("now") Instant now, Pageable limit);

    /** Заказы рейса в указанных статусах; сортировка по id задаёт единый порядок блокировок. */
    @Query("SELECT o.id FROM PurchaseOrder o WHERE o.tripId = :tripId AND o.status IN :statuses ORDER BY o.id")
    List<UUID> findIdsByTrip(@Param("tripId") Long tripId, @Param("statuses") java.util.Collection<OrderStatus> statuses);
}
