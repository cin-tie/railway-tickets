package cintie.railway.catalogservice.reference;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import cintie.railway.catalogservice.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class PassengerCategoryService {

    private final PassengerCategoryRepository repo;

    @Transactional(readOnly = true)
    public List<PassengerCategoryDto.Response> list() {
        return repo.findAll(Sort.by(Sort.Direction.DESC, "coefficient")).stream()
                .map(PassengerCategoryDto.Response::from).toList();
    }

    public PassengerCategoryDto.Response create(PassengerCategoryDto.Request req) {
        if (repo.existsById(req.code())) {
            throw ApiException.conflict("Категория " + req.code() + " уже есть");
        }
        checkAgeRule(req.code(), req.maxAge());
        PassengerCategory c = new PassengerCategory();
        c.setCode(req.code());
        apply(c, req);
        return PassengerCategoryDto.Response.from(repo.saveAndFlush(c));
    }

    public PassengerCategoryDto.Response update(String code, PassengerCategoryDto.Request req) {
        PassengerCategory c = find(code);
        if (!code.equals(req.code())) {
            throw ApiException.unprocessable("Код категории изменить нельзя");
        }
        checkAgeRule(code, req.maxAge());
        apply(c, req);
        return PassengerCategoryDto.Response.from(repo.saveAndFlush(c));
    }

    public void delete(String code) {
        PassengerCategory c = find(code);
        if (c.getMaxAge() == null) {
            throw ApiException.unprocessable(
                    "Категорию без ограничения возраста удалять нельзя: по ней считается обычный билет");
        }
        repo.delete(c);
        repo.flush();
    }

    private PassengerCategory find(String code) {
        return repo.findById(code).orElseThrow(() -> ApiException.notFound("Категория пассажира", code));
    }

    /** Категория без возраста («взрослая») должна быть ровно одна, иначе непонятно, кого считать взрослым. */
    private void checkAgeRule(String code, Integer maxAge) {
        if (maxAge == null && repo.existsByMaxAgeIsNullAndCodeNot(code)) {
            throw ApiException.unprocessable("Категория без ограничения возраста уже есть, она должна быть одна");
        }
    }

    private void apply(PassengerCategory c, PassengerCategoryDto.Request req) {
        c.setName(req.name());
        c.setCoefficient(req.coefficient().setScale(2, RoundingMode.HALF_UP));
        c.setMaxAge(req.maxAge());
    }
}
