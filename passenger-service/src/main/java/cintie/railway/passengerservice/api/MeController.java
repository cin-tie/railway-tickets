package cintie.railway.passengerservice.api;

import java.util.List;
import java.util.UUID;

import cintie.railway.passengerservice.account.AccountDto;
import cintie.railway.passengerservice.account.AccountService;
import cintie.railway.passengerservice.traveler.TravelerDto;
import cintie.railway.passengerservice.traveler.TravelerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Учётная запись и пассажиры текущего пользователя. */
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class MeController {

    private final AccountService accounts;
    private final TravelerService travelers;

    @GetMapping
    public AccountDto.Response me(@AuthenticationPrincipal Jwt jwt) {
        return accounts.me(jwt);
    }

    @GetMapping("/travelers")
    public List<TravelerDto.Response> list(@AuthenticationPrincipal Jwt jwt) {
        return travelers.list(accounts.currentAccountId(jwt));
    }

    @PostMapping("/travelers")
    @ResponseStatus(HttpStatus.CREATED)
    public TravelerDto.Response add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TravelerDto.Request req) {
        return travelers.add(accounts.currentAccountId(jwt), req);
    }

    /** Добавить или обновить «меня». */
    @PostMapping("/travelers/self")
    public TravelerDto.Response saveSelf(@AuthenticationPrincipal Jwt jwt,
                                         @Valid @RequestBody TravelerDto.Request req) {
        return travelers.saveSelf(accounts.currentAccountId(jwt), req);
    }

    @PutMapping("/travelers/{id}")
    public TravelerDto.Response update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                       @Valid @RequestBody TravelerDto.Request req) {
        return travelers.update(accounts.currentAccountId(jwt), id, req);
    }

    @DeleteMapping("/travelers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        travelers.delete(accounts.currentAccountId(jwt), id);
    }
}
