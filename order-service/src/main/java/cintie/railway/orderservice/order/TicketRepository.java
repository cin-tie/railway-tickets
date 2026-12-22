package cintie.railway.orderservice.order;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    List<Ticket> findByOrderIdOrderByCarriageNumberAscSeatNumberAsc(UUID orderId);

    List<Ticket> findByOrderIdIn(Collection<UUID> orderIds);

    @Modifying
    @Query("UPDATE Ticket t SET t.status = :status WHERE t.orderId = :orderId")
    int updateStatus(@Param("orderId") UUID orderId, @Param("status") TicketStatus status);

    /** Документы из списка, по которым уже есть активный заказ на пересекающийся участок этого рейса. */
    @Query("""
            SELECT DISTINCT t.documentNumber FROM Ticket t, PurchaseOrder o
            WHERE t.orderId = o.id AND o.tripId = :tripId AND o.status IN :statuses
              AND o.fromOrder < :toOrder AND o.toOrder > :fromOrder
              AND t.documentNumber IN :documents
            """)
    List<String> findBusyDocuments(@Param("tripId") Long tripId, @Param("statuses") Collection<OrderStatus> statuses,
                                   @Param("fromOrder") int fromOrder, @Param("toOrder") int toOrder,
                                   @Param("documents") Collection<String> documents);
}
