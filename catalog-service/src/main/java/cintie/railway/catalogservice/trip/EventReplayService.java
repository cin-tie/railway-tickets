package cintie.railway.catalogservice.trip;

import java.time.Instant;
import java.util.List;

import cintie.railway.catalogservice.route.RouteStopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class EventReplayService {

    private final TripRepository trips;
    private final TripCarriageRepository tripCarriages;
    private final RouteStopRepository routeStops;
    private final TripEvents events;

    /** Кладёт trip.scheduled в outbox для всех будущих рейсов в статусе SCHEDULED. */
    public int replayScheduled() {
        List<Trip> list = trips.findByStatusAndDepartureAtAfterOrderByDepartureAt(
                TripStatus.SCHEDULED, Instant.now());
        for (Trip t : list) {
            events.scheduled(t, routeStops.countByRouteId(t.getRoute().getId()),
                    tripCarriages.findByTrip(t.getId()));
        }
        return list.size();
    }
}
