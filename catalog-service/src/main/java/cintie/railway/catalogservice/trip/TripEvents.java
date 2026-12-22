package cintie.railway.catalogservice.trip;

import java.time.Instant;
import java.util.List;

import cintie.railway.catalogservice.events.Events;
import cintie.railway.catalogservice.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Формирует события рейсов и кладёт их в outbox в текущей транзакции. */
@Component
@RequiredArgsConstructor
public class TripEvents {

    public record CarriagePayload(int carriageNumber, String carriageType, int seatsCount) {}

    public record ScheduledPayload(Long tripId, String routeCode, String trainNumber,
                                   String departureAt, int stopsCount, List<CarriagePayload> carriages) {}

    public record CancelledPayload(Long tripId, String cancelledAt) {}

    private final OutboxService outbox;

    public void scheduled(Trip trip, int stopsCount, List<TripCarriage> carriages) {
        List<CarriagePayload> wagons = carriages.stream()
                .map(c -> new CarriagePayload(c.getId().getCarriageNumber(),
                        c.getCarriageType().getCode(), c.getCarriageType().getSeatsCount()))
                .toList();
        outbox.add(Events.TRIP_SCHEDULED, new ScheduledPayload(
                trip.getId(), trip.getRoute().getCode(), trip.getRoute().getTrain().getNumber(),
                trip.getDepartureAt().toString(), stopsCount, wagons));
    }

    public void cancelled(Trip trip) {
        outbox.add(Events.TRIP_CANCELLED, new CancelledPayload(trip.getId(), Instant.now().toString()));
    }
}
