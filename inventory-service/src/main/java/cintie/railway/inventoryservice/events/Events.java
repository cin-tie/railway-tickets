package cintie.railway.inventoryservice.events;

public final class Events {
    private Events() {}

    public static final String EXCHANGE = "railway.events";
    public static final String DEAD_LETTER_EXCHANGE = "railway.events.dlx";

    public static final String TRIP_SCHEDULED = "trip.scheduled";
    public static final String TRIP_CANCELLED = "trip.cancelled";

    public static final String TRIP_QUEUE = "inventory.trip-events";
    public static final String TRIP_DEAD_QUEUE = "inventory.trip-events.dead";
}
