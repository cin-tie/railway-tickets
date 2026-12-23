package cintie.railway.notificationservice.events;

/** Контракт событий: что слушает notification-service. */
public final class Events {
    private Events() {}

    public static final String EXCHANGE = "railway.events";
    public static final String DEAD_LETTER_EXCHANGE = "railway.events.dlx";

    public static final String ORDER_CONFIRMED = "order.confirmed";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String ORDER_REFUNDED = "order.refunded";

    public static final String QUEUE = "notification.events";
    public static final String DEAD_QUEUE = "notification.events.dead";
}
