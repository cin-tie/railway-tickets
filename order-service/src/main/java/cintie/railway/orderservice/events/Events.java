package cintie.railway.orderservice.events;

/** Контракт событий. Что публикует order-service и что он слушает. */
public final class Events {
    private Events() {}

    public static final String EXCHANGE = "railway.events";
    public static final String DEAD_LETTER_EXCHANGE = "railway.events.dlx";

    // публикуем
    public static final String ORDER_CREATED = "order.created";
    public static final String ORDER_RESERVED = "order.reserved";
    public static final String ORDER_CONFIRMED = "order.confirmed";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String ORDER_REFUND_REQUESTED = "order.refund-requested";

    // слушаем
    public static final String SEATS_RESERVED = "seats.reserved";
    public static final String SEATS_REJECTED = "seats.rejected";
    public static final String SEATS_EXPIRED = "seats.expired";
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";
    public static final String TRIP_CANCELLED = "trip.cancelled";
    public static final String ORDER_REFUNDED = "order.refunded";

    public static final String SAGA_QUEUE = "order.saga-events";
    public static final String SAGA_DEAD_QUEUE = "order.saga-events.dead";
}
