package cintie.railway.catalogservice.station;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/stations")
@RequiredArgsConstructor
public class StationController {

    private final StationService service;

    @GetMapping
    public List<StationDto.Response> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public StationDto.Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StationDto.Response create(@Valid @RequestBody StationDto.Request req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public StationDto.Response update(@PathVariable Long id, @Valid @RequestBody StationDto.Request req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
