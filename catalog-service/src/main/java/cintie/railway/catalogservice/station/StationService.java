package cintie.railway.catalogservice.station;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;

import cintie.railway.catalogservice.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class StationService {

    private static final String DEFAULT_TIMEZONE = "Europe/Minsk";

    private final StationRepository repo;

    @Transactional(readOnly = true)
    public List<StationDto.Response> list() {
        return repo.findAll(Sort.by("code")).stream().map(StationDto.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public StationDto.Response get(Long id) {
        return StationDto.Response.from(find(id));
    }

    public StationDto.Response create(StationDto.Request req) {
        if (repo.existsByCode(req.code())) {
            throw ApiException.conflict("Станция с кодом " + req.code() + " уже есть");
        }
        Station s = new Station();
        apply(s, req);
        return StationDto.Response.from(repo.saveAndFlush(s));
    }

    public StationDto.Response update(Long id, StationDto.Request req) {
        Station s = find(id);
        if (repo.existsByCodeAndIdNot(req.code(), id)) {
            throw ApiException.conflict("Станция с кодом " + req.code() + " уже есть");
        }
        apply(s, req);
        return StationDto.Response.from(repo.saveAndFlush(s));
    }

    public void delete(Long id) {
        repo.delete(find(id));
        repo.flush();   // если станция входит в маршрут, ошибка внешнего ключа вылетит здесь (409)
    }

    private Station find(Long id) {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Станция", id));
    }

    private void apply(Station s, StationDto.Request req) {
        String tz = (req.timezone() == null || req.timezone().isBlank()) ? DEFAULT_TIMEZONE : req.timezone();
        try {
            ZoneId.of(tz);
        } catch (DateTimeException e) {
            throw ApiException.badRequest("Неизвестный часовой пояс: " + tz);
        }
        s.setCode(req.code());
        s.setName(req.name());
        s.setCity(req.city());
        s.setTimezone(tz);
    }
}
