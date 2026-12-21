package cintie.railway.catalogservice.fare;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/fares")
@RequiredArgsConstructor
public class FareController {

    private final FareService service;

    @GetMapping
    public List<FareDto.Response> list(@RequestParam(required = false) Long routeId) {
        return service.list(routeId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FareDto.Response create(@Valid @RequestBody FareDto.Request req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public FareDto.Response update(@PathVariable Long id, @Valid @RequestBody FareDto.Request req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
