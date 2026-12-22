package cintie.railway.inventoryservice.seat;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SeatController {

    private final SeatService service;

    /** Схема мест рейса на участке от остановки from до остановки to (номера остановок маршрута). */
    @GetMapping("/trips/{id}/seats")
    public SeatDto.SeatMap seats(@PathVariable long id, @RequestParam int from, @RequestParam int to) {
        return service.seatMap(id, from, to);
    }

    @GetMapping("/trips/{id}/availability")
    public SeatDto.Availability availability(@PathVariable long id, @RequestParam int from, @RequestParam int to) {
        return service.availability(id, from, to);
    }

    /** Доступность сразу для нескольких рейсов: нужна шлюзу для выдачи поиска. */
    @PostMapping("/availability/batch")
    public List<SeatDto.Availability> batch(@Valid @RequestBody SeatDto.BatchRequest req) {
        return service.batch(req.items());
    }

    @GetMapping("/reservations")
    public List<SeatDto.ReservationView> reservations(@RequestParam UUID orderId) {
        return service.reservations(orderId);
    }
}
