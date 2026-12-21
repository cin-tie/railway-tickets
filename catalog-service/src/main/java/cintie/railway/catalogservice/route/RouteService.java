package cintie.railway.catalogservice.route;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.station.Station;
import cintie.railway.catalogservice.station.StationRepository;
import cintie.railway.catalogservice.train.Train;
import cintie.railway.catalogservice.train.TrainRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class RouteService {

    private final RouteRepository routes;
    private final RouteStopRepository stops;
    private final TrainRepository trains;
    private final StationRepository stations;

    @Transactional(readOnly = true)
    public List<RouteDto.Response> list() {
        List<Route> all = routes.findAll(Sort.by("code"));
        if (all.isEmpty()) {
            return List.of();
        }
        Map<Long, List<RouteStop>> byRoute = stops
                .findByRouteIdInOrderByRouteIdAscStopOrderAsc(all.stream().map(Route::getId).toList())
                .stream().collect(Collectors.groupingBy(s -> s.getRoute().getId()));
        return all.stream()
                .map(r -> RouteDto.Response.of(r, byRoute.getOrDefault(r.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public RouteDto.Response get(Long id) {
        return RouteDto.Response.of(find(id), stops.findByRouteIdOrderByStopOrder(id));
    }

    public RouteDto.Response create(RouteDto.Request req) {
        if (routes.existsByCode(req.code())) {
            throw ApiException.conflict("Маршрут с кодом " + req.code() + " уже есть");
        }
        Route r = new Route();
        apply(r, req);
        return RouteDto.Response.of(routes.saveAndFlush(r), List.of());
    }

    public RouteDto.Response update(Long id, RouteDto.Request req) {
        Route r = find(id);
        if (routes.existsByCodeAndIdNot(req.code(), id)) {
            throw ApiException.conflict("Маршрут с кодом " + req.code() + " уже есть");
        }
        apply(r, req);
        routes.saveAndFlush(r);
        return RouteDto.Response.of(r, stops.findByRouteIdOrderByStopOrder(id));
    }

    public void delete(Long id) {
        Route r = find(id);
        if (routes.hasTrips(id)) {
            throw ApiException.conflict("У маршрута есть рейсы, удалить его нельзя");
        }
        routes.delete(r);
        routes.flush();   // если есть тарифы, внешний ключ даст 409
    }

    /** Полная замена списка остановок с проверкой всех правил расписания. */
    public RouteDto.Response setStops(Long id, RouteDto.StopsRequest req) {
        Route route = find(id);
        if (routes.hasTrips(id)) {
            throw ApiException.conflict("По маршруту уже созданы рейсы: остановки менять нельзя, "
                    + "иначе разойдутся данные в других сервисах. Создайте новый маршрут");
        }
        List<RouteStop> built = build(route, req.stops());
        stops.deleteByRouteId(id);
        return RouteDto.Response.of(route, stops.saveAll(built));
    }

    private List<RouteStop> build(Route route, List<RouteDto.StopItem> items) {
        int n = items.size();
        if (n < 2) {
            throw ApiException.unprocessable("В маршруте должно быть минимум 2 остановки");
        }

        List<String> codes = items.stream().map(RouteDto.StopItem::stationCode).toList();
        if (new HashSet<>(codes).size() != n) {
            throw ApiException.unprocessable("Станция не может встречаться в маршруте дважды");
        }
        Map<String, Station> byCode = stations.findByCodeIn(codes).stream()
                .collect(Collectors.toMap(Station::getCode, s -> s));

        List<RouteStop> result = new ArrayList<>();
        RouteDto.StopItem prev = null;
        for (int i = 0; i < n; i++) {
            RouteDto.StopItem cur = items.get(i);
            boolean first = i == 0;
            boolean last = i == n - 1;
            String at = "Остановка №" + (i + 1) + " (" + cur.stationCode() + "): ";

            Station station = byCode.get(cur.stationCode());
            if (station == null) {
                throw ApiException.unprocessable(at + "неизвестная станция");
            }

            if (first) {
                if (cur.arrivalOffsetMin() != null) {
                    throw ApiException.unprocessable(at + "у первой остановки не бывает прибытия");
                }
                if (!Integer.valueOf(0).equals(cur.departureOffsetMin())) {
                    throw ApiException.unprocessable(at + "отправление с первой остановки должно быть равно 0 минут");
                }
                if (cur.distanceKm() != 0) {
                    throw ApiException.unprocessable(at + "километраж первой остановки должен быть 0");
                }
            } else {
                if (cur.arrivalOffsetMin() == null) {
                    throw ApiException.unprocessable(at + "нужно время прибытия");
                }
                if (cur.distanceKm() <= prev.distanceKm()) {
                    throw ApiException.unprocessable(at + "километраж должен строго возрастать");
                }
                if (cur.arrivalOffsetMin() <= prev.departureOffsetMin()) {
                    throw ApiException.unprocessable(at + "прибытие должно быть позже отправления с предыдущей остановки");
                }
            }

            if (last) {
                if (cur.departureOffsetMin() != null) {
                    throw ApiException.unprocessable(at + "у последней остановки не бывает отправления");
                }
            } else if (!first) {
                if (cur.departureOffsetMin() == null) {
                    throw ApiException.unprocessable(at + "нужно время отправления");
                }
                if (cur.departureOffsetMin() < cur.arrivalOffsetMin()) {
                    throw ApiException.unprocessable(at + "отправление не может быть раньше прибытия");
                }
            }

            RouteStop s = new RouteStop();
            s.setRoute(route);
            s.setStopOrder(i + 1);
            s.setStation(station);
            s.setArrivalOffsetMin(cur.arrivalOffsetMin());
            s.setDepartureOffsetMin(cur.departureOffsetMin());
            s.setDistanceKm(cur.distanceKm());
            result.add(s);
            prev = cur;
        }
        return result;
    }

    private Route find(Long id) {
        return routes.findById(id).orElseThrow(() -> ApiException.notFound("Маршрут", id));
    }

    private void apply(Route r, RouteDto.Request req) {
        Train train = trains.findById(req.trainId())
                .orElseThrow(() -> ApiException.unprocessable("Неизвестный поезд: " + req.trainId()));
        boolean active = req.active() == null || req.active();
        if (active && !train.isActive()) {
            throw ApiException.unprocessable("Нельзя назначить на активный маршрут неактивный поезд");
        }
        r.setCode(req.code());
        r.setName(req.name());
        r.setTrain(train);
        r.setActive(active);
    }
}
