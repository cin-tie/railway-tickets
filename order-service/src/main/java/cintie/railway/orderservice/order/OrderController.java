package cintie.railway.orderservice.order;

import java.util.UUID;

import cintie.railway.orderservice.common.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService service;
    private final OrderQueryService query;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto.Response create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OrderDto.CreateRequest req) {
        return service.create(jwt, req);
    }

    @GetMapping
    public PageResponse<OrderDto.Response> list(@RequestParam(required = false) UUID accountId,
                                                @RequestParam(required = false) Long tripId,
                                                @RequestParam(required = false) OrderStatus status,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return query.list(accountId, tripId, status, page, size);
    }

    @GetMapping("/{id}")
    public OrderDto.Response get(@PathVariable UUID id) {
        return query.get(id);
    }

    @PostMapping("/{id}/cancel")
    public OrderDto.Response cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.cancel(id, jwt);
    }
}
