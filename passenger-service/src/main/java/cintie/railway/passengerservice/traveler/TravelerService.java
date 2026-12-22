package cintie.railway.passengerservice.traveler;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import cintie.railway.passengerservice.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Работает с пассажирами конкретной учётной записи. Права доступа к учётке проверены выше (AccountService),
 * поэтому здесь везде достаточно accountId.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class TravelerService {

    private final TravelerRepository travelers;
    private final TravelerValidator validator;

    @Value("${railway.max-travelers-per-account:30}")
    private int maxPerAccount;

    @Transactional(readOnly = true)
    public List<TravelerDto.Response> list(UUID accountId) {
        return travelers.findByAccountIdOrderBySelfDescLastNameAscFirstNameAsc(accountId).stream()
                .map(TravelerDto.Response::from).toList();
    }

    public TravelerDto.Response add(UUID accountId, TravelerDto.Request req) {
        TravelerValidator.Data data = validator.normalize(req);
        checkLimit(accountId);
        if (travelers.existsByAccountIdAndDocumentNumber(accountId, data.documentNumber())) {
            throw ApiException.conflict("Пассажир с документом " + data.documentNumber()
                    + " уже добавлен на эту учётную запись");
        }
        return TravelerDto.Response.from(create(accountId, data, false));
    }

    /** «Я»: создаёт запись, если её нет, иначе обновляет существующую. */
    public TravelerDto.Response saveSelf(UUID accountId, TravelerDto.Request req) {
        TravelerValidator.Data data = validator.normalize(req);
        Optional<Traveler> existing = travelers.findByAccountIdAndSelfTrue(accountId);
        if (existing.isPresent()) {
            return TravelerDto.Response.from(update(accountId, existing.get(), data));
        }
        checkLimit(accountId);
        if (travelers.existsByAccountIdAndDocumentNumber(accountId, data.documentNumber())) {
            throw ApiException.conflict("Пассажир с документом " + data.documentNumber()
                    + " уже добавлен на эту учётную запись");
        }
        return TravelerDto.Response.from(create(accountId, data, true));
    }

    public TravelerDto.Response update(UUID accountId, UUID id, TravelerDto.Request req) {
        Traveler t = find(accountId, id);
        return TravelerDto.Response.from(update(accountId, t, validator.normalize(req)));
    }

    public void delete(UUID accountId, UUID id) {
        Traveler t = find(accountId, id);
        if (t.isSelf()) {
            throw ApiException.unprocessable("Запись «Я» удалить нельзя, её можно только изменить");
        }
        travelers.delete(t);
        travelers.flush();
    }

    /**
     * Данные пассажиров для заказа. Все должны принадлежать этой учётной записи и не повторяться.
     * Порядок ответа совпадает с порядком в запросе.
     */
    @Transactional(readOnly = true)
    public List<TravelerDto.Response> resolve(UUID accountId, List<UUID> ids) {
        if (new HashSet<>(ids).size() != ids.size()) {
            throw ApiException.unprocessable("Один и тот же пассажир указан в заказе дважды");
        }
        Map<UUID, Traveler> found = travelers.findByAccountIdAndIdIn(accountId, ids).stream()
                .collect(Collectors.toMap(Traveler::getId, Function.identity()));
        List<UUID> missing = ids.stream().filter(id -> !found.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            throw ApiException.unprocessable("Пассажиры не найдены на этой учётной записи: " + missing);
        }
        return ids.stream().map(id -> TravelerDto.Response.from(found.get(id))).toList();
    }

    // ---------- внутренние методы ----------

    private Traveler find(UUID accountId, UUID id) {
        // ищем по паре (id, учётная запись): чужой id неотличим от несуществующего
        return travelers.findByIdAndAccountId(id, accountId)
                .orElseThrow(() -> ApiException.notFound("Пассажир", id));
    }

    private void checkLimit(UUID accountId) {
        if (travelers.countByAccountId(accountId) >= maxPerAccount) {
            throw ApiException.unprocessable("На учётной записи не может быть больше "
                    + maxPerAccount + " пассажиров");
        }
    }

    private Traveler create(UUID accountId, TravelerValidator.Data d, boolean self) {
        Traveler t = new Traveler();
        t.setAccountId(accountId);
        t.setSelf(self);
        apply(t, d);
        return travelers.saveAndFlush(t);
    }

    private Traveler update(UUID accountId, Traveler t, TravelerValidator.Data d) {
        if (travelers.existsByAccountIdAndDocumentNumberAndIdNot(accountId, d.documentNumber(), t.getId())) {
            throw ApiException.conflict("Пассажир с документом " + d.documentNumber()
                    + " уже добавлен на эту учётную запись");
        }
        apply(t, d);
        return travelers.saveAndFlush(t);
    }

    private void apply(Traveler t, TravelerValidator.Data d) {
        t.setLastName(d.lastName());
        t.setFirstName(d.firstName());
        t.setMiddleName(d.middleName());
        t.setBirthDate(d.birthDate());
        t.setPhone(d.phone());
        t.setDocumentType(d.documentType());
        t.setDocumentNumber(d.documentNumber());
    }
}
