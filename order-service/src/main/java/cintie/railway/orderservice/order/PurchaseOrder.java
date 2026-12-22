package cintie.railway.orderservice.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Назван PurchaseOrder, а не Order: Order это ключевое слово в JPQL (ORDER BY). */
@Entity
@Table(name = "orders")
@Getter
@Setter
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID accountId;
    private String createdBy;
    private Long tripId;
    private Integer fromOrder;
    private Integer toOrder;
    private String fromStationCode;
    private String fromStationName;
    private String toStationCode;
    private String toStationName;
    private String trainNumber;
    private Instant departureAt;
    private Instant arrivalAt;
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private OrderStatus status;

    private String cancelReason;
    private BigDecimal totalAmount;
    private BigDecimal refundAmount;
    private String currency;
    private Instant expiresAt;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    /** Оптимистичная блокировка: параллельная правка заказа даёт 409, а не потерянное обновление. */
    @Version
    private Long version;

    @PreUpdate
    protected void touch() {
        updatedAt = Instant.now();
    }
}
