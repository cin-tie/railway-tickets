package cintie.railway.catalogservice.events;

/** Имена обмена и событий. Это контракт с остальными сервисами, менять осторожно. */
public final class Events {
    private Events() {}

    public static final String EXCHANGE = "railway.events";

    public static final String TRIP_SCHEDULED = "trip.scheduled";
    public static final String TRIP_CANCELLED = "trip.cancelled";
}
