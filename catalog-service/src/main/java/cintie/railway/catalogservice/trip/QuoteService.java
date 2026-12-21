package cintie.railway.catalogservice.trip;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.common.StationRef;
import cintie.railway.catalogservice.common.Times;
import cintie.railway.catalogservice.config.RailwayProperties;
import cintie.railway.catalogservice.fare.Fare;
import cintie.railway.catalogservice.fare.PricingService;
import cintie.railway.catalogservice.reference.CarriageType;
import cintie.railway.catalogservice.reference.PassengerCategory;
import cintie.railway.catalogservice.route.Route;
import cintie.railway.catalogservice.route.RouteStop;
import cintie.railway.catalogservice.route.RouteStopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class QuoteService {

    private final TripRepository trips;
    private final TripCarriageRepository tripCarriages;
    private final RouteStopRepository routeStops;
    private final PricingService pricing;
    private final RailwayProperties props;

    public QuoteDto.Response quote(Long tripId, QuoteDto.Request req) {
        Trip trip = trips.findById(tripId).orElseThrow(() -> ApiException.notFound("Рейс", tripId));
        if (trip.getStatus() != TripStatus.SCHEDULED) {
            throw ApiException.unprocessable("Рейс не принимает заказы, его статус: " + trip.getStatus());
        }
        RailwayProperties.Sales sales = props.sales();
        if (req.tickets().size() > sales.maxTicketsPerOrder()) {
            throw ApiException.unprocessable("В одном заказе не больше " + sales.maxTicketsPerOrder() + " билетов");
        }

        // участок: станции должны быть на маршруте рейса, посадка раньше высадки
        Route route = trip.getRoute();
        List<RouteStop> stops = routeStops.findByRouteIdOrderByStopOrder(route.getId());
        RouteStop from = stop(stops, req.fromStation());
        RouteStop to = stop(stops, req.toStation());
        if (from.getStopOrder() >= to.getStopOrder()) {
            throw ApiException.unprocessable("Станция посадки должна быть раньше станции высадки");
        }

        // окно продаж считаем от отправления со станции посадки
        Instant departure = trip.getDepartureAt().plus(Duration.ofMinutes(from.getDepartureOffsetMin()));
        Instant now = Instant.now();
        if (Duration.between(now, departure).toMinutes() < sales.closeMinutesBeforeDeparture()) {
            throw ApiException.unprocessable("Продажа закрыта: до отправления меньше "
                    + sales.closeMinutesBeforeDeparture() + " минут");
        }
        if (departure.isAfter(now.plus(Duration.ofDays(sales.openDaysAhead())))) {
            throw ApiException.unprocessable("Продажа ещё не открыта: билеты продаются не раньше чем за "
                    + sales.openDaysAhead() + " дней");
        }

        LocalDate onDate = departure.atZone(ZoneId.of(from.getStation().getTimezone())).toLocalDate();
        int km = to.getDistanceKm() - from.getDistanceKm();

        Map<Integer, TripCarriage> wagons = tripCarriages.findByTrip(tripId).stream()
                .collect(Collectors.toMap(c -> c.getId().getCarriageNumber(), c -> c));
        Map<String, Fare> fares = pricing.activeFares(route.getId(), onDate);
        List<PassengerCategory> categories = pricing.allCategories();

        List<QuoteDto.TicketLine> lines = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (QuoteDto.Item it : req.tickets()) {
            String at = "Вагон " + it.carriageNumber() + ", место " + it.seatNumber() + ": ";

            TripCarriage wagon = wagons.get(it.carriageNumber());
            if (wagon == null) {
                throw ApiException.unprocessable(at + "такого вагона нет в рейсе");
            }
            CarriageType type = wagon.getCarriageType();
            if (it.seatNumber() > type.getSeatsCount()) {
                throw ApiException.unprocessable(at + "в вагоне типа " + type.getCode()
                        + " только " + type.getSeatsCount() + " мест");
            }
            if (!seen.add(it.carriageNumber() + "/" + it.seatNumber())) {
                throw ApiException.unprocessable(at + "место указано в заказе дважды");
            }
            Fare fare = fares.get(type.getCode());
            if (fare == null) {
                throw ApiException.unprocessable(at + "нет действующего тарифа для типа вагона "
                        + type.getCode() + " на " + onDate);
            }

            PassengerCategory category = pricing.resolveCategory(categories, it.birthDate(), onDate);
            BigDecimal price = PricingService.price(fare.getPricePerKm(), km, category.getCoefficient());
            lines.add(new QuoteDto.TicketLine(it.carriageNumber(), it.seatNumber(),
                    type.getCode(), category.getCode(), price));
            total = total.add(price);
        }

        Instant arrival = trip.getDepartureAt().plus(Duration.ofMinutes(to.getArrivalOffsetMin()));
        return new QuoteDto.Response(trip.getId(), route.getCode(), route.getTrain().getNumber(),
                StationRef.of(from.getStation()), StationRef.of(to.getStation()),
                from.getStopOrder(), to.getStopOrder(),
                Times.at(departure, from.getStation()), Times.at(arrival, to.getStation()),
                km, props.currency(), lines, total);
    }

    private RouteStop stop(List<RouteStop> stops, String stationCode) {
        return stops.stream().filter(s -> s.getStation().getCode().equals(stationCode)).findFirst()
                .orElseThrow(() -> ApiException.unprocessable(
                        "Станция " + stationCode + " не входит в маршрут рейса"));
    }
}
