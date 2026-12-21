package cintie.railway.catalogservice.train;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.reference.CarriageType;
import cintie.railway.catalogservice.reference.CarriageTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TrainService {

    private final TrainRepository trains;
    private final TrainCarriageRepository carriages;
    private final CarriageTypeRepository carriageTypes;

    @Transactional(readOnly = true)
    public List<TrainDto.Response> list() {
        List<Train> all = trains.findAll(Sort.by("number"));
        if (all.isEmpty()) {
            return List.of();
        }
        Map<Long, List<TrainCarriage>> byTrain = carriages
                .findByTrainIdInOrderByTrainIdAscCarriageNumberAsc(all.stream().map(Train::getId).toList())
                .stream().collect(Collectors.groupingBy(c -> c.getTrain().getId()));
        return all.stream()
                .map(t -> TrainDto.Response.of(t, byTrain.getOrDefault(t.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public TrainDto.Response get(Long id) {
        Train t = find(id);
        return TrainDto.Response.of(t, carriages.findByTrainIdOrderByCarriageNumber(id));
    }

    public TrainDto.Response create(TrainDto.Request req) {
        if (trains.existsByNumber(req.number())) {
            throw ApiException.conflict("Поезд с номером " + req.number() + " уже есть");
        }
        Train t = new Train();
        apply(t, req);
        return TrainDto.Response.of(trains.saveAndFlush(t), List.of());
    }

    public TrainDto.Response update(Long id, TrainDto.Request req) {
        Train t = find(id);
        if (trains.existsByNumberAndIdNot(req.number(), id)) {
            throw ApiException.conflict("Поезд с номером " + req.number() + " уже есть");
        }
        apply(t, req);
        trains.saveAndFlush(t);
        return TrainDto.Response.of(t, carriages.findByTrainIdOrderByCarriageNumber(id));
    }

    public void delete(Long id) {
        trains.delete(find(id));
        trains.flush();   // поезд назначен на маршрут: внешний ключ даст 409
    }

    /** Полная замена состава. Рейсы хранят свой снимок состава, поэтому уже созданные не меняются. */
    public TrainDto.Response setCarriages(Long id, TrainDto.CarriagesRequest req) {
        Train train = find(id);
        List<TrainDto.CarriageItem> items = req.carriages();

        long distinct = items.stream().map(TrainDto.CarriageItem::carriageNumber).distinct().count();
        if (distinct != items.size()) {
            throw ApiException.unprocessable("Номера вагонов в составе должны быть уникальны");
        }

        Map<String, CarriageType> types = carriageTypes
                .findByCodeIn(items.stream().map(TrainDto.CarriageItem::carriageTypeCode).distinct().toList())
                .stream().collect(Collectors.toMap(CarriageType::getCode, t -> t));
        for (TrainDto.CarriageItem item : items) {
            if (!types.containsKey(item.carriageTypeCode())) {
                throw ApiException.unprocessable("Неизвестный тип вагона: " + item.carriageTypeCode());
            }
        }

        carriages.deleteByTrainId(id);
        List<TrainCarriage> saved = carriages.saveAll(items.stream()
                .sorted(Comparator.comparing(TrainDto.CarriageItem::carriageNumber))
                .map(i -> {
                    TrainCarriage c = new TrainCarriage();
                    c.setTrain(train);
                    c.setCarriageNumber(i.carriageNumber());
                    c.setCarriageType(types.get(i.carriageTypeCode()));
                    return c;
                }).toList());
        return TrainDto.Response.of(train, saved);
    }

    private Train find(Long id) {
        return trains.findById(id).orElseThrow(() -> ApiException.notFound("Поезд", id));
    }

    private void apply(Train t, TrainDto.Request req) {
        t.setNumber(req.number());
        t.setName(req.name());
        t.setKind(req.kind());
        t.setActive(req.active() == null || req.active());
    }
}
