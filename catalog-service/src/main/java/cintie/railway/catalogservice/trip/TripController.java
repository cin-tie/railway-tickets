package cintie.railway.catalogservice.trip;

import java.time.LocalDate;
import java.util.List;

import cintie.railway.catalogservice.common.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class TripController {

    private final TripService trips;
    private final TripSearchService search;
    private final QuoteService quotes;

    @GetMapping("/trips")
    public PageResponse<TripDto.Summary> list(
            @RequestParam(required = false) Long routeId,
            @RequestParam(required = false) TripStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return trips.list(routeId, status, from, to, page, size);
    }

    /** Должен идти до /trips/{id}: "search" не число, но так порядок виден сразу. */
    @GetMapping("/trips/search")
    public List<TripDto.SearchResult> search(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return search.search(from, to, date);
    }

    @GetMapping("/trips/{id}")
    public TripDto.Detail get(@PathVariable Long id) {
        return trips.get(id);
    }

    @PostMapping("/trips")
    @ResponseStatus(HttpStatus.CREATED)
    public TripDto.Detail create(@Valid @RequestBody TripDto.CreateRequest req) {
        return trips.create(req);
    }

    @PostMapping("/trips/{id}/cancel")
    public TripDto.Detail cancel(@PathVariable Long id) {
        return trips.cancel(id);
    }

    @PostMapping("/routes/{routeId}/trips/generate")
    public TripDto.GenerateResponse generate(@PathVariable Long routeId,
                                             @Valid @RequestBody TripDto.GenerateRequest req) {
        return trips.generate(routeId, req);
    }

    @PostMapping("/trips/{id}/quote")
    public QuoteDto.Response quote(@PathVariable Long id, @Valid @RequestBody QuoteDto.Request req) {
        return quotes.quote(id, req);
    }
}
