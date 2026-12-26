package cintie.railway.orderservice.order;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import cintie.railway.orderservice.client.CatalogClient;
import cintie.railway.orderservice.client.PassengerClient;
import cintie.railway.orderservice.client.RemoteCalls;
import cintie.railway.orderservice.common.ApiException;
import cintie.railway.orderservice.config.RailwayProperties;
import cintie.railway.orderservice.security.Actors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Команды над заказом. Класс сам не транзакционный: сначала идут сетевые вызовы (долгие, могут упасть),
 * и только потом короткая транзакция БД. Так соединение с базой не занято, пока мы ждём другой сервис.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    /** Заказы в этих статусах занимают место и «держат» пассажира на участке. */
    private static final Set<OrderStatus> ACTIVE = EnumSet.of(
            OrderStatus.PENDING, OrderStatus.RESERVED, OrderStatus.CONFIRMED, OrderStatus.REFUND_PENDING);

    private final PassengerClient passengers;
    private final CatalogClient catalog;
    private final RemoteCalls remote;
    private final OrderRepository orders;
    private final TicketRepository tickets;
    private final OrderTransitions transitions;
    private final OrderEvents events;
    private final OrderQueryService query;
    private final RefundPolicy refundPolicy;
    private final TransactionTemplate tx;
    private final RailwayProperties props;

    public OrderDto.Response create(Jwt jwt, OrderDto.CreateRequest req) {
        // 1. проверки, которым не нужна сеть
        if (req.tickets().size() > props.maxTicketsPerOrder()) {
            throw ApiException.unprocessable("В одном заказе не больше " + props.maxTicketsPerOrder() + " билетов");
        }
        Set<UUID> travelerIds = new HashSet<>();
        Set<String> seats = new HashSet<>();
        for (OrderDto.TicketItem t : req.tickets()) {
            if (!travelerIds.add(t.travelerId())) {
                throw ApiException.unprocessable("Один и тот же пассажир указан в заказе дважды");
            }
            if (!seats.add(t.carriageNumber() + "/" + t.seatNumber())) {
                throw ApiException.unprocessable("Вагон " + t.carriageNumber() + ", место " + t.seatNumber()
                        + ": место указано в заказе дважды");
            }
        }
        String token = jwt.getTokenValue();
        String actor = Actors.of(jwt);

        // 2. синхронный вызов: данные выбранных пассажиров (проверка, что они принадлежат этой учётке)
        List<UUID> ids = req.tickets().stream().map(OrderDto.TicketItem::travelerId).toList();
        PassengerClient.Resolved resolved = remote.call("passenger-service",
                () -> passengers.resolve(token, req.accountId(), ids));
        Map<UUID, PassengerClient.Traveler> byId = resolved.travelers().stream()
                .collect(Collectors.toMap(PassengerClient.Traveler::id, Function.identity()));
        for (UUID id : ids) {
            if (!byId.containsKey(id)) {
                throw ApiException.badGateway("passenger-service не вернул данные пассажира " + id);
            }
        }

        // 3. синхронный вызов: цены, категории, снимок рейса, окно продаж, существование мест
        List<CatalogClient.Item> items = req.tickets().stream()
                .map(t -> new CatalogClient.Item(t.carriageNumber(), t.seatNumber(),
                        byId.get(t.travelerId()).birthDate()))
                .toList();
        CatalogClient.QuoteRequest quoteRequest =
                new CatalogClient.QuoteRequest(req.fromStation(), req.toStation(), items);
        CatalogClient.Quote quote = remote.call("catalog-service",
                () -> catalog.quote(token, req.tripId(), quoteRequest));

        // 4. один человек не может ехать дважды на пересекающихся участках одного рейса
        Map<String, PassengerClient.Traveler> byDocument = resolved.travelers().stream()
                .collect(Collectors.toMap(PassengerClient.Traveler::documentNumber, Function.identity(), (a, b) -> a));
        List<String> busy = tickets.findBusyDocuments(req.tripId(), ACTIVE,
                quote.fromOrder(), quote.toOrder(), byDocument.keySet());
        if (!busy.isEmpty()) {
            String names = busy.stream().map(d -> byDocument.get(d).lastName() + " " + byDocument.get(d).firstName())
                    .collect(Collectors.joining(", "));
            throw ApiException.unprocessable("У пассажира уже есть активный билет на пересекающийся участок "
                    + "этого рейса: " + names);
        }

        // 5. короткая транзакция: заказ, билеты, история и событие order.created
        UUID id = tx.execute(status -> persist(req, actor, resolved, byId, quote));
        return query.get(id);
    }

    /**
     * Отмена администратором.
     * PENDING и RESERVED отменяются сразу (деньги ещё не списаны или будут возвращены сагой),
     * CONFIRMED уходит в возврат по правилам RefundPolicy, force=true возвращает 100% всегда.
     */
    public OrderDto.Response cancel(UUID id, Jwt jwt, boolean force) {
        String actor = Actors.of(jwt);
        tx.executeWithoutResult(status -> {
            PurchaseOrder o = orders.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Заказ", id));
            switch (o.getStatus()) {
                case PENDING, RESERVED -> transitions.cancel(o, "BY_ADMIN", actor);
                case CONFIRMED -> {
                    RefundPolicy.Result r = refundPolicy.calculate(
                            o.getTotalAmount(), o.getDepartureAt(), Instant.now(), force);
                    if (!r.allowed()) {
                        throw ApiException.unprocessable(r.message());
                    }
                    transitions.requestRefund(o, r.amount(), force ? "BY_ADMIN_FORCED" : "BY_ADMIN", actor);
                }
                case REFUND_PENDING -> throw ApiException.conflict(
                        "Возврат уже оформлен и ожидает платёжный сервис");
                default -> throw ApiException.conflict("Заказ уже закрыт, его статус: " + o.getStatus());
            }
        });
        return query.get(id);
    }

    /** Сколько вернётся, если отменить заказ сейчас. Ничего не меняет. */
    public RefundPolicy.Result refundPreview(UUID id, boolean force) {
        PurchaseOrder o = orders.findById(id).orElseThrow(() -> ApiException.notFound("Заказ", id));
        if (o.getStatus() != OrderStatus.CONFIRMED) {
            throw ApiException.conflict("Возврат возможен только для оплаченного заказа (CONFIRMED), сейчас: "
                    + o.getStatus());
        }
        return refundPolicy.calculate(o.getTotalAmount(), o.getDepartureAt(), Instant.now(), force);
    }

    private UUID persist(OrderDto.CreateRequest req, String actor, PassengerClient.Resolved resolved,
                         Map<UUID, PassengerClient.Traveler> byId, CatalogClient.Quote quote) {
        PurchaseOrder o = new PurchaseOrder();
        o.setAccountId(resolved.accountId());
        o.setCreatedBy(actor);
        o.setTripId(req.tripId());
        o.setFromOrder(quote.fromOrder());
        o.setToOrder(quote.toOrder());
        o.setFromStationCode(quote.from().code());
        o.setFromStationName(quote.from().name());
        o.setToStationCode(quote.to().code());
        o.setToStationName(quote.to().name());
        o.setTrainNumber(quote.trainNumber());
        o.setDepartureAt(OffsetDateTime.parse(quote.departureAt()).toInstant());
        o.setArrivalAt(OffsetDateTime.parse(quote.arrivalAt()).toInstant());
        o.setContactEmail(resolved.email());
        o.setStatus(OrderStatus.PENDING);
        o.setTotalAmount(quote.total());
        o.setCurrency(quote.currency());
        // PENDING ждёт ответа inventory не дольше pending-timeout-minutes
        o.setExpiresAt(Instant.now().plus(props.pendingTimeoutMinutes(), ChronoUnit.MINUTES));
        orders.saveAndFlush(o);

        Map<String, CatalogClient.Line> lines = quote.tickets().stream().collect(Collectors.toMap(
                l -> l.carriageNumber() + "/" + l.seatNumber(), Function.identity()));
        List<Ticket> list = new ArrayList<>();
        for (OrderDto.TicketItem item : req.tickets()) {
            String key = item.carriageNumber() + "/" + item.seatNumber();
            CatalogClient.Line line = lines.get(key);
            if (line == null) {
                throw ApiException.badGateway("Каталог не вернул цену для места " + key);
            }
            PassengerClient.Traveler p = byId.get(item.travelerId());
            Ticket t = new Ticket();
            t.setOrderId(o.getId());
            t.setCarriageNumber(line.carriageNumber());
            t.setSeatNumber(line.seatNumber());
            t.setCarriageType(line.carriageType());
            t.setCategory(line.category());
            t.setPrice(line.price());
            t.setTravelerId(p.id());
            t.setLastName(p.lastName());
            t.setFirstName(p.firstName());
            t.setMiddleName(p.middleName());
            t.setBirthDate(java.time.LocalDate.parse(p.birthDate()));
            t.setPhone(p.phone());
            t.setDocumentType(p.documentType());
            t.setDocumentNumber(p.documentNumber());
            list.add(t);
        }
        tickets.saveAll(list);

        transitions.recordCreated(o, actor);
        events.created(o, list);
        return o.getId();
    }
}
