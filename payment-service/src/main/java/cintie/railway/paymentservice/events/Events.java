package cintie.railway.paymentservice.events;

/** Контракт событий платежей. */
public final class Events {
    private Events() {}

    public static final String EXCHANGE = "railway.events";
    public static final String DEAD_LETTER_EXCHANGE = "railway.events.dlx";

    // слушаем
    public static final String ORDER_RESERVED = "order.reserved";
    public static final String ORDER_REFUND_REQUESTED = "order.refund-requested";
    public static final String PAYMENT_QUEUE = "payment.events";
    public static final String PAYMENT_DEAD_QUEUE = "payment.events.dead";

    // публикуем
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";
}
