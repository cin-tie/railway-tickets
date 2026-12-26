package cintie.railway.orderservice.order;

import java.time.LocalDate;
import java.util.UUID;

import cintie.railway.orderservice.common.PageResponse;
import cintie.railway.orderservice.stats.StatsDto;
import cintie.railway.orderservice.stats.StatsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
    private final StatsService stats;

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

    @GetMapping("/stats")
    public StatsDto.Response stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return stats.stats(from, to);
    }

    @GetMapping("/{id}")
    public OrderDto.Response get(@PathVariable UUID id) {
        return query.get(id);
    }

    @GetMapping("/{id}/refund-preview")
    public RefundPolicy.Result refundPreview(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean force) {
        return service.refundPreview(id, force);
    }

    /** Тело необязательно: без него force = false. */
    @PostMapping("/{id}/cancel")
    public OrderDto.Response cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                    @RequestBody(required = false) OrderDto.CancelRequest req) {
        boolean force = req != null && Boolean.TRUE.equals(req.force());
        return service.cancel(id, jwt, force);
    }
}
