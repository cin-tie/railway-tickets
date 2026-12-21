package cintie.railway.catalogservice.fare;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.reference.PassengerCategory;
import cintie.railway.catalogservice.reference.PassengerCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PricingService {

    private final FareRepository fares;
    private final PassengerCategoryRepository categories;

    /** Единственное место, где считаются деньги: км × тариф × коэффициент, одно округление в конце. */
    public static BigDecimal price(BigDecimal pricePerKm, int km, BigDecimal coefficient) {
        return pricePerKm
                .multiply(BigDecimal.valueOf(km))
                .multiply(coefficient)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Действующие на дату тарифы маршрута: код типа вагона -> тариф. */
    public Map<String, Fare> activeFares(Long routeId, LocalDate date) {
        return fares.findActive(routeId, date).stream()
                .collect(Collectors.toMap(f -> f.getCarriageType().getCode(), f -> f));
    }

    /** Цены взрослого билета на участок длиной km, от дешёвого вагона к дорогому. */
    public Map<String, BigDecimal> adultPrices(Long routeId, LocalDate date, int km) {
        BigDecimal coefficient = adultCategory(categories.findAll()).getCoefficient();
        return activeFares(routeId, date).values().stream()
                .sorted(Comparator.comparing(Fare::getPricePerKm))
                .collect(Collectors.toMap(
                        f -> f.getCarriageType().getCode(),
                        f -> price(f.getPricePerKm(), km, coefficient),
                        (a, b) -> a,
                        LinkedHashMap::new));
    }

    public List<PassengerCategory> allCategories() {
        return categories.findAll();
    }

    /**
     * Категория по возрасту в полных годах на дату отправления.
     * Берём категорию с наименьшим max_age, которому возраст не превышает; иначе «взрослую».
     */
    public PassengerCategory resolveCategory(List<PassengerCategory> all, LocalDate birthDate, LocalDate onDate) {
        if (birthDate.isAfter(onDate)) {
            throw ApiException.unprocessable("Дата рождения " + birthDate + " позже даты отправления");
        }
        int age = Period.between(birthDate, onDate).getYears();
        return all.stream()
                .filter(c -> c.getMaxAge() != null && age <= c.getMaxAge())
                .min(Comparator.comparing(PassengerCategory::getMaxAge))
                .orElseGet(() -> adultCategory(all));
    }

    private PassengerCategory adultCategory(List<PassengerCategory> all) {
        return all.stream().filter(c -> c.getMaxAge() == null).findFirst()
                .orElseThrow(() -> ApiException.unprocessable("В справочнике нет категории без ограничения возраста"));
    }
}
