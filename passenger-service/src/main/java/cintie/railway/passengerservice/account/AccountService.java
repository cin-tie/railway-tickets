package cintie.railway.passengerservice.account;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import cintie.railway.passengerservice.common.ApiException;
import cintie.railway.passengerservice.common.PageResponse;
import cintie.railway.passengerservice.security.JwtRoles;
import cintie.railway.passengerservice.traveler.Traveler;
import cintie.railway.passengerservice.traveler.TravelerRepository;
import cintie.railway.passengerservice.traveler.TravelerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accounts;
    private final TravelerRepository travelers;
    private final TravelerService travelerService;

    // ---------- «моя» учётная запись ----------

    /** Учётная запись текущего пользователя с пассажирами. Создаётся при первом обращении. */
    public AccountDto.Response me(Jwt jwt) {
        Account a = ensureAccount(jwt);
        return toResponse(a);
    }

    public UUID currentAccountId(Jwt jwt) {
        return ensureAccount(jwt).getId();
    }

    /**
     * Находит учётку по sub из токена. Если её нет:
     *  - есть учётка с тем же email без входа (завёл кассир): привязываем, но только при подтверждённом email;
     *  - иначе создаём новую.
     */
    private Account ensureAccount(Jwt jwt) {
        UUID subject = subject(jwt);
        Optional<Account> found = accounts.findByKeycloakId(subject);
        if (found.isPresent()) {
            return requireActive(found.get());
        }

        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw ApiException.unprocessable("В токене нет email: у пользователя в Keycloak он не заполнен");
        }
        email = email.trim();

        Optional<Account> byEmail = accounts.findByEmailIgnoreCase(email);
        if (byEmail.isPresent()) {
            Account a = byEmail.get();
            if (a.getKeycloakId() != null) {
                throw ApiException.conflict("Этот email уже связан с другим пользователем");
            }
            if (!Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"))) {
                throw ApiException.forbidden("Подтвердите email, чтобы получить доступ к учётной записи");
            }
            a.setKeycloakId(subject);   // привязка: клиент видит пассажиров, добавленных кассиром
            return requireActive(accounts.saveAndFlush(a));
        }

        accounts.insertIfAbsent(UUID.randomUUID(), subject, email);
        Account created = accounts.findByKeycloakId(subject)
                .orElseThrow(() -> ApiException.conflict("Не удалось создать учётную запись: email уже занят"));
        return requireActive(created);
    }

    // ---------- доступ к чужой учётке (администратор) и проверка владельца ----------

    /** Администратору доступна любая учётка, пассажиру только своя. */
    public Account accessible(UUID accountId, Jwt jwt) {
        Account a = require(accountId);
        if (!JwtRoles.isAdmin(jwt) && !Objects.equals(a.getKeycloakId(), subject(jwt))) {
            throw ApiException.forbidden("Это чужая учётная запись");
        }
        return a;
    }

    /** Для order-service: данные выбранных пассажиров учётной записи. */
    @Transactional(readOnly = true)
    public AccountDto.ResolveResponse resolve(Jwt jwt, AccountDto.ResolveRequest req) {
        Account a = accessible(req.accountId(), jwt);
        if (!a.isActive()) {
            throw ApiException.unprocessable("Учётная запись заблокирована");
        }
        return new AccountDto.ResolveResponse(a.getId(), a.getEmail(),
                travelerService.resolve(a.getId(), req.travelerIds()));
    }

    // ---------- администратор ----------

    @Transactional(readOnly = true)
    public PageResponse<AccountDto.Response> search(String query, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Account> result;
        if (query == null || query.isBlank()) {
            result = accounts.findAll(pageable);
        } else {
            // служебные символы LIKE убираем, чтобы «%» и «_» в запросе не превращались в маски
            String q = query.trim().toLowerCase(Locale.ROOT).replaceAll("[%_\\\\]", "");
            String digits = q.replaceAll("\\D", "");
            // по телефону ищем по цифрам, но только если их хотя бы три, иначе поиск бесполезен
            String phoneLike = digits.length() >= 3 ? "%" + digits + "%" : "#none#";
            result = accounts.search("%" + q + "%", phoneLike, pageable);
        }

        List<Account> content = result.getContent();
        Map<UUID, List<Traveler>> byAccount = content.isEmpty() ? Map.of()
                : travelers.findByAccountIdInOrderBySelfDescLastNameAscFirstNameAsc(
                                content.stream().map(Account::getId).toList())
                        .stream().collect(Collectors.groupingBy(Traveler::getAccountId));

        return new PageResponse<>(
                content.stream().map(a -> AccountDto.Response.of(a, byAccount.getOrDefault(a.getId(), List.of()))).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public AccountDto.Response get(UUID id) {
        return toResponse(require(id));
    }

    /** Учётная запись для клиента, который ещё не регистрировался (кассир, колл-центр). */
    public AccountDto.Response create(AccountDto.CreateRequest req) {
        String email = req.email().trim();
        if (accounts.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Учётная запись с email " + email + " уже есть");
        }
        Account a = new Account();
        a.setEmail(email);
        return AccountDto.Response.of(accounts.saveAndFlush(a), List.of());
    }

    public AccountDto.Response setActive(UUID id, boolean active) {
        Account a = require(id);
        a.setActive(active);
        accounts.saveAndFlush(a);
        return toResponse(a);
    }

    // ---------- внутренние методы ----------

    private Account require(UUID id) {
        return accounts.findById(id).orElseThrow(() -> ApiException.notFound("Учётная запись", id));
    }

    private Account requireActive(Account a) {
        if (!a.isActive()) {
            throw ApiException.forbidden("Учётная запись заблокирована");
        }
        return a;
    }

    private AccountDto.Response toResponse(Account a) {
        return AccountDto.Response.of(a,
                travelers.findByAccountIdOrderBySelfDescLastNameAscFirstNameAsc(a.getId()));
    }

    private UUID subject(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.forbidden("В токене некорректный идентификатор пользователя");
        }
    }
}
