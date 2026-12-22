package cintie.railway.passengerservice.api;

import java.util.List;
import java.util.UUID;

import cintie.railway.passengerservice.account.AccountDto;
import cintie.railway.passengerservice.account.AccountService;
import cintie.railway.passengerservice.common.PageResponse;
import cintie.railway.passengerservice.traveler.TravelerDto;
import cintie.railway.passengerservice.traveler.TravelerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Управление учётными записями и их пассажирами. Доступно только роли ADMIN (см. SecurityConfig). */
@RestController
@RequestMapping("/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accounts;
    private final TravelerService travelers;

    @GetMapping
    public PageResponse<AccountDto.Response> search(@RequestParam(required = false) String query,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return accounts.search(query, page, size);
    }

    @GetMapping("/{id}")
    public AccountDto.Response get(@PathVariable UUID id) {
        return accounts.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDto.Response create(@Valid @RequestBody AccountDto.CreateRequest req) {
        return accounts.create(req);
    }

    @PutMapping("/{id}/active")
    public AccountDto.Response setActive(@PathVariable UUID id, @Valid @RequestBody AccountDto.ActiveRequest req) {
        return accounts.setActive(id, req.active());
    }

    @GetMapping("/{id}/travelers")
    public List<TravelerDto.Response> travelers(@PathVariable UUID id) {
        accounts.get(id);   // 404, если учётной записи нет
        return travelers.list(id);
    }

    @PostMapping("/{id}/travelers")
    @ResponseStatus(HttpStatus.CREATED)
    public TravelerDto.Response addTraveler(@PathVariable UUID id, @Valid @RequestBody TravelerDto.Request req) {
        accounts.get(id);
        return travelers.add(id, req);
    }

    @PutMapping("/{id}/travelers/{travelerId}")
    public TravelerDto.Response updateTraveler(@PathVariable UUID id, @PathVariable UUID travelerId,
                                               @Valid @RequestBody TravelerDto.Request req) {
        accounts.get(id);
        return travelers.update(id, travelerId, req);
    }

    @DeleteMapping("/{id}/travelers/{travelerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTraveler(@PathVariable UUID id, @PathVariable UUID travelerId) {
        accounts.get(id);
        travelers.delete(id, travelerId);
    }
}
