package cintie.railway.catalogservice.trip;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.common.PageResponse;
import cintie.railway.catalogservice.common.StationRef;
import cintie.railway.catalogservice.common.Times;
import cintie.railway.catalogservice.config.RailwayProperties;
import cintie.railway.catalogservice.route.Route;
import cintie.railway.catalogservice.route.RouteRepository;
import cintie.railway.catalogservice.route.RouteStop;
import cintie.railway.catalogservice.route.RouteStopRepository;
import cintie.railway.catalogservice.train.TrainCarriage;
import cintie.railway.catalogservice.train.TrainCarriageRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TripService {

    private static final int MAX_PERIOD_DAYS = 366;

    private final TripRepository trips;
    private final TripCarriageRepository tripCarriages;
    private final RouteRepository routes;
    private final RouteStopRepository routeStops;
    private final TrainCarriageRepository trainCarriages;
    private final RailwayProperties props;

    /** Всё, что нужно знать о маршруте для создания рейсов. */
    private record Ctx(Route route, List<RouteStop> stops, List<TrainCarriage> carriages, ZoneId zone) {}

    // ---------- чтение ----------

    @Transactional(readOnly = true)
    public PageResponse<TripDto.Summary> list(Long routeId, TripStatus status, LocalDate from, LocalDate to,
                                              int page, int size) {
        ZoneId zone = props.zoneId();
        LocalDate fromDate = from != null ? from : LocalDate.now(zone);
        LocalDate toDate = to != null ? to : fromDate.plusDays(30);
        checkPeriod(fromDate, toDate);

        Instant start = fromDate.atStartOfDay(zone).toInstant();
        Instant end = toDate.plusDays(1).atStartOfDay(zone).toInstant();

        Specification<Trip> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (routeId != null) {
                p.add(cb.equal(root.get("route").get("id"), routeId));
            }
            if (status != null) {
                p.add(cb.equal(root.get("status"), status));
            }
            p.add(cb.greaterThanOrEqualTo(root.get("departureAt"), start));
            p.add(cb.lessThan(root.get("departureAt"), end));
            return cb.and(p.toArray(new Predicate[0]));
        };

        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<Trip> result = trips.findAll(spec,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by("departureAt")));

        // остановки всех маршрутов страницы одним запросом
        Map<Long, List<RouteStop>> stopsByRoute = result.isEmpty() ? Map.of()
                : routeStops.findByRouteIdInOrderByRouteIdAscStopOrderAsc(
                                result.getContent().stream().map(t -> t.getRoute().getId()).distinct().toList())
                        .stream().collect(Collectors.groupingBy(s -> s.getRoute().getId()));

        List<TripDto.Summary> content = result.getContent().stream()
                .map(t -> summary(t, stopsByRoute.get(t.getRoute().getId())))
                .toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public TripDto.Detail get(Long id) {
        return detail(find(id));
    }

    // ---------- создание ----------

    public TripDto.Detail create(TripDto.CreateRequest req) {
        Route route = routes.findById(req.routeId())
                .orElseThrow(() -> ApiException.unprocessable("Неизвестный маршрут: " + req.routeId()));
        Ctx ctx = loadContext(route);

        Instant departure = req.departureAt().atZone(ctx.zone()).toInstant();
        if (!departure.isAfter(Instant.now())) {
            throw ApiException.unprocessable("Рейс можно создать только на будущее время");
        }
        if (trips.existsByRouteIdAndDepartureAt(route.getId(), departure)) {
            throw ApiException.conflict("Рейс маршрута " + route.getCode() + " на это время уже существует");
        }
        return detail(createTrip(ctx, departure));
    }

    /** Массовое создание рейсов по дням недели. Повторный запуск безопасен: дубли пропускаются. */
    public TripDto.GenerateResponse generate(Long routeId, TripDto.GenerateRequest req) {
        Route route = routes.findById(routeId).orElseThrow(() -> ApiException.notFound("Маршрут", routeId));
        Ctx ctx = loadContext(route);
        checkPeriod(req.fromDate(), req.toDate());

        Instant rangeFrom = req.fromDate().atStartOfDay(ctx.zone()).toInstant();
        Instant rangeTo = req.toDate().plusDays(1).atStartOfDay(ctx.zone()).toInstant();
        Set<Instant> existing = new HashSet<>(trips.findDepartures(routeId, rangeFrom, rangeTo));

        Instant now = Instant.now();
        int created = 0;
        int skippedExisting = 0;
        int skippedPast = 0;
        for (LocalDate day = req.fromDate(); !day.isAfter(req.toDate()); day = day.plusDays(1)) {
            if (!req.daysOfWeek().contains(day.getDayOfWeek())) {
                continue;
            }
            Instant departure = day.atTime(req.departureTime()).atZone(ctx.zone()).toInstant();
            if (!departure.isAfter(now)) {
                skippedPast++;
            } else if (existing.contains(departure)) {
                skippedExisting++;
            } else {
                createTrip(ctx, departure);
                created++;
            }
        }
        return new TripDto.GenerateResponse(created, skippedExisting, skippedPast);
    }

    // ---------- отмена ----------

    public TripDto.Detail cancel(Long id) {
        Trip t = find(id);
        if (t.getStatus() != TripStatus.SCHEDULED) {
            throw ApiException.conflict("Отменить можно только рейс в статусе SCHEDULED, сейчас: " + t.getStatus());
        }
        if (!t.getDepartureAt().isAfter(Instant.now())) {
            throw ApiException.unprocessable("Рейс уже отправился, отменить его нельзя");
        }
        t.setStatus(TripStatus.CANCELLED);
        trips.saveAndFlush(t);
        // TODO (шаг с RabbitMQ): записать событие trip.cancelled в outbox в этой же транзакции
        return detail(t);
    }

    // ---------- внутренние методы ----------

    private Ctx loadContext(Route route) {
        if (!route.isActive()) {
            throw ApiException.unprocessable("Маршрут " + route.getCode() + " неактивен");
        }
        if (!route.getTrain().isActive()) {
            throw ApiException.unprocessable("Поезд " + route.getTrain().getNumber() + " неактивен");
        }
        List<RouteStop> stops = routeStops.findByRouteIdOrderByStopOrder(route.getId());
        if (stops.size() < 2) {
            throw ApiException.unprocessable("У маршрута не заданы остановки");
        }
        List<TrainCarriage> carriages = trainCarriages.findByTrainIdOrderByCarriageNumber(route.getTrain().getId());
        if (carriages.isEmpty()) {
            throw ApiException.unprocessable("У поезда " + route.getTrain().getNumber() + " пустой состав вагонов");
        }
        return new Ctx(route, stops, carriages, ZoneId.of(stops.get(0).getStation().getTimezone()));
    }

    /** Создаёт рейс и копирует в него состав поезда (снимок). */
    private Trip createTrip(Ctx ctx, Instant departure) {
        Trip t = new Trip();
        t.setRoute(ctx.route());
        t.setDepartureAt(departure);
        trips.save(t);   // IDENTITY: INSERT выполняется сразу, id уже известен

        List<TripCarriage> snapshot = ctx.carriages().stream().map(c -> {
            TripCarriage tc = new TripCarriage();
            tc.setId(new TripCarriageId(t.getId(), c.getCarriageNumber()));
            tc.setTrip(t);
            tc.setCarriageType(c.getCarriageType());
            return tc;
        }).toList();
        tripCarriages.saveAll(snapshot);
        // TODO (шаг с RabbitMQ): записать событие trip.scheduled в outbox в этой же транзакции
        return t;
    }

    private void checkPeriod(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw ApiException.unprocessable("Конец периода раньше начала");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_PERIOD_DAYS) {
            throw ApiException.unprocessable("Период не должен превышать " + MAX_PERIOD_DAYS + " дней");
        }
    }

    private Trip find(Long id) {
        return trips.findById(id).orElseThrow(() -> ApiException.notFound("Рейс", id));
    }

    private TripDto.Summary summary(Trip t, List<RouteStop> stops) {
        RouteStop first = stops.get(0);
        RouteStop last = stops.get(stops.size() - 1);
        Route r = t.getRoute();
        return new TripDto.Summary(t.getId(), r.getId(), r.getCode(), r.getName(), r.getTrain().getNumber(),
                t.getStatus(), StationRef.of(first.getStation()), StationRef.of(last.getStation()),
                Times.at(t.getDepartureAt(), first.getDepartureOffsetMin(), first.getStation()),
                Times.at(t.getDepartureAt(), last.getArrivalOffsetMin(), last.getStation()));
    }

    private TripDto.Detail detail(Trip t) {
        List<RouteStop> stops = routeStops.findByRouteIdOrderByStopOrder(t.getRoute().getId());
        List<TripDto.StopView> stopViews = stops.stream()
                .map(s -> new TripDto.StopView(s.getStopOrder(), StationRef.of(s.getStation()),
                        Times.at(t.getDepartureAt(), s.getArrivalOffsetMin(), s.getStation()),
                        Times.at(t.getDepartureAt(), s.getDepartureOffsetMin(), s.getStation()),
                        s.getDistanceKm()))
                .toList();
        List<TripDto.CarriageView> carriageViews = tripCarriages.findByTrip(t.getId()).stream()
                .map(c -> new TripDto.CarriageView(c.getId().getCarriageNumber(),
                        c.getCarriageType().getCode(), c.getCarriageType().getName(),
                        c.getCarriageType().getSeatsCount()))
                .toList();
        return new TripDto.Detail(summary(t, stops), stopViews, carriageViews);
    }
}
