package cintie.railway.catalogservice.reference;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/carriage-types")
@RequiredArgsConstructor
public class CarriageTypeController {

    private final CarriageTypeService service;

    @GetMapping
    public List<CarriageTypeDto.Response> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public CarriageTypeDto.Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CarriageTypeDto.Response create(@Valid @RequestBody CarriageTypeDto.Request req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public CarriageTypeDto.Response update(@PathVariable Long id, @Valid @RequestBody CarriageTypeDto.Request req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
