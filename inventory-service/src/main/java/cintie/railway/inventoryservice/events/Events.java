package cintie.railway.inventoryservice.events;

public final class Events {
    private Events() {}

    public static final String EXCHANGE = "railway.events";
    public static final String DEAD_LETTER_EXCHANGE = "railway.events.dlx";

    // слушаем: рейсы
    public static final String TRIP_SCHEDULED = "trip.scheduled";
    public static final String TRIP_CANCELLED = "trip.cancelled";
    public static final String TRIP_QUEUE = "inventory.trip-events";
    public static final String TRIP_DEAD_QUEUE = "inventory.trip-events.dead";

    // слушаем: заказы
    public static final String ORDER_CREATED = "order.created";
    public static final String ORDER_CONFIRMED = "order.confirmed";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String ORDER_REFUNDED = "order.refunded";
    public static final String ORDER_QUEUE = "inventory.order-events";
    public static final String ORDER_DEAD_QUEUE = "inventory.order-events.dead";

    // публикуем
    public static final String SEATS_RESERVED = "seats.reserved";
    public static final String SEATS_REJECTED = "seats.rejected";
    public static final String SEATS_EXPIRED = "seats.expired";
}
