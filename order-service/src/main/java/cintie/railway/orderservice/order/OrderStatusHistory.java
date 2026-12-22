package cintie.railway.orderservice.order;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "order_status_history")
@Getter
@Setter
public class OrderStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID orderId;
    private String fromStatus;
    private String toStatus;
    private String reason;
    private String actor;
    private Instant createdAt = Instant.now();

    public static OrderStatusHistory of(UUID orderId, String from, String to, String reason, String actor) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.orderId = orderId;
        h.fromStatus = from;
        h.toStatus = to;
        h.reason = reason;
        h.actor = actor;
        return h;
    }
}
