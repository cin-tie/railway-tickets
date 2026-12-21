package cintie.railway.catalogservice.train;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/trains")
@RequiredArgsConstructor
public class TrainController {

    private final TrainService service;

    @GetMapping
    public List<TrainDto.Response> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public TrainDto.Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TrainDto.Response create(@Valid @RequestBody TrainDto.Request req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public TrainDto.Response update(@PathVariable Long id, @Valid @RequestBody TrainDto.Request req) {
        return service.update(id, req);
    }

    @PutMapping("/{id}/carriages")
    public TrainDto.Response setCarriages(@PathVariable Long id, @Valid @RequestBody TrainDto.CarriagesRequest req) {
        return service.setCarriages(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
