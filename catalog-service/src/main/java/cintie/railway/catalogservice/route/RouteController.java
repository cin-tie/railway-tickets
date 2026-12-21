package cintie.railway.catalogservice.route;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/routes")
@RequiredArgsConstructor
public class RouteController {

    private final RouteService service;

    @GetMapping
    public List<RouteDto.Response> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public RouteDto.Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RouteDto.Response create(@Valid @RequestBody RouteDto.Request req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public RouteDto.Response update(@PathVariable Long id, @Valid @RequestBody RouteDto.Request req) {
        return service.update(id, req);
    }

    @PutMapping("/{id}/stops")
    public RouteDto.Response setStops(@PathVariable Long id, @Valid @RequestBody RouteDto.StopsRequest req) {
        return service.setStops(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
