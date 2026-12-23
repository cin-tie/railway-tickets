package cintie.railway.paymentservice.payment;

/** Значения совпадают с CHECK в таблице payment. */
public enum PaymentStatus {
    PENDING, COMPLETED, FAILED, REFUNDED, PARTIALLY_REFUNDED
}
