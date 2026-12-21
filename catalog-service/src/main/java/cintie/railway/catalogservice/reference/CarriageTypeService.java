package cintie.railway.catalogservice.reference;

import java.util.List;

import cintie.railway.catalogservice.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class CarriageTypeService {

    private final CarriageTypeRepository repo;

    @Transactional(readOnly = true)
    public List<CarriageTypeDto.Response> list() {
        return repo.findAll(Sort.by("id")).stream().map(CarriageTypeDto.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public CarriageTypeDto.Response get(Long id) {
        return CarriageTypeDto.Response.from(find(id));
    }

    public CarriageTypeDto.Response create(CarriageTypeDto.Request req) {
        if (repo.existsByCode(req.code())) {
            throw ApiException.conflict("Тип вагона с кодом " + req.code() + " уже есть");
        }
        CarriageType t = new CarriageType();
        t.setCode(req.code());
        t.setName(req.name());
        t.setSeatsCount(req.seatsCount());
        return CarriageTypeDto.Response.from(repo.saveAndFlush(t));
    }

    public CarriageTypeDto.Response update(Long id, CarriageTypeDto.Request req) {
        CarriageType t = find(id);
        if (repo.existsByCodeAndIdNot(req.code(), id)) {
            throw ApiException.conflict("Тип вагона с кодом " + req.code() + " уже есть");
        }
        boolean structural = !t.getCode().equals(req.code()) || !t.getSeatsCount().equals(req.seatsCount());
        if (structural && repo.isInUse(id)) {
            throw ApiException.conflict("Тип вагона уже используется в составах и рейсах: "
                    + "менять код и число мест нельзя, можно изменить только название");
        }
        t.setCode(req.code());
        t.setName(req.name());
        t.setSeatsCount(req.seatsCount());
        return CarriageTypeDto.Response.from(repo.saveAndFlush(t));
    }

    public void delete(Long id) {
        repo.delete(find(id));
        repo.flush();
    }

    private CarriageType find(Long id) {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Тип вагона", id));
    }
}
