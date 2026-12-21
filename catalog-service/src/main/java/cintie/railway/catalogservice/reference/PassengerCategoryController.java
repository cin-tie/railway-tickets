package cintie.railway.catalogservice.reference;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/passenger-categories")
@RequiredArgsConstructor
public class PassengerCategoryController {

    private final PassengerCategoryService service;

    @GetMapping
    public List<PassengerCategoryDto.Response> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PassengerCategoryDto.Response create(@Valid @RequestBody PassengerCategoryDto.Request req) {
        return service.create(req);
    }

    @PutMapping("/{code}")
    public PassengerCategoryDto.Response update(@PathVariable String code,
                                                @Valid @RequestBody PassengerCategoryDto.Request req) {
        return service.update(code, req);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        service.delete(code);
    }
}
