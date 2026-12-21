package cintie.railway.catalogservice.fare;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.reference.CarriageType;
import cintie.railway.catalogservice.reference.CarriageTypeRepository;
import cintie.railway.catalogservice.route.Route;
import cintie.railway.catalogservice.route.RouteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class FareService {

    /** Для бессрочного тарифа в проверке пересечений используем далёкую дату. */
    private static final LocalDate OPEN_END = LocalDate.of(9999, 12, 31);

    private final FareRepository fares;
    private final RouteRepository routes;
    private final CarriageTypeRepository carriageTypes;

    @Transactional(readOnly = true)
    public List<FareDto.Response> list(Long routeId) {
        List<Fare> list = routeId == null
                ? fares.findAllByOrderByRouteIdAscCarriageTypeIdAscValidFromAsc()
                : fares.findByRouteIdOrderByCarriageTypeIdAscValidFromAsc(routeId);
        return list.stream().map(FareDto.Response::from).toList();
    }

    public FareDto.Response create(FareDto.Request req) {
        Fare f = new Fare();
        apply(f, req, -1L);   // -1: у нового тарифа ещё нет id, исключать из проверки нечего
        return FareDto.Response.from(fares.saveAndFlush(f));
    }

    public FareDto.Response update(Long id, FareDto.Request req) {
        Fare f = fares.findById(id).orElseThrow(() -> ApiException.notFound("Тариф", id));
        apply(f, req, id);
        return FareDto.Response.from(fares.saveAndFlush(f));
    }

    public void delete(Long id) {
        Fare f = fares.findById(id).orElseThrow(() -> ApiException.notFound("Тариф", id));
        fares.delete(f);
        fares.flush();
    }

    private void apply(Fare f, FareDto.Request req, Long excludeId) {
        Route route = routes.findById(req.routeId())
                .orElseThrow(() -> ApiException.unprocessable("Неизвестный маршрут: " + req.routeId()));
        CarriageType type = carriageTypes.findByCode(req.carriageTypeCode())
                .orElseThrow(() -> ApiException.unprocessable("Неизвестный тип вагона: " + req.carriageTypeCode()));

        if (req.validTo() != null && req.validTo().isBefore(req.validFrom())) {
            throw ApiException.unprocessable("Дата окончания тарифа раньше даты начала");
        }
        LocalDate to = req.validTo() != null ? req.validTo() : OPEN_END;
        if (fares.countOverlapping(route.getId(), type.getId(), excludeId, req.validFrom(), to) > 0) {
            throw ApiException.conflict("Для маршрута " + route.getCode() + " и типа вагона " + type.getCode()
                    + " уже есть тариф, действующий в этот период");
        }

        f.setRoute(route);
        f.setCarriageType(type);
        f.setPricePerKm(req.pricePerKm().setScale(4, RoundingMode.HALF_UP));
        f.setValidFrom(req.validFrom());
        f.setValidTo(req.validTo());
    }
}
