package cintie.railway.orderservice.order;

/** Значения совпадают с CHECK в таблице orders. */
public enum OrderStatus {
    PENDING, RESERVED, CONFIRMED, CANCELLED, REJECTED, REFUND_PENDING, REFUNDED
}
