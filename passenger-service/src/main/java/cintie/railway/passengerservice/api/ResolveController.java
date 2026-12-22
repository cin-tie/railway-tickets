package cintie.railway.passengerservice.api;

import cintie.railway.passengerservice.account.AccountDto;
import cintie.railway.passengerservice.account.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Вызывается order-service при создании заказа: «выбранные id пассажиров -> их полные данные». */
@RestController
@RequestMapping("/travelers")
@RequiredArgsConstructor
public class ResolveController {

    private final AccountService accounts;

    @PostMapping("/resolve")
    public AccountDto.ResolveResponse resolve(@AuthenticationPrincipal Jwt jwt,
                                              @Valid @RequestBody AccountDto.ResolveRequest req) {
        return accounts.resolve(jwt, req);
    }
}
