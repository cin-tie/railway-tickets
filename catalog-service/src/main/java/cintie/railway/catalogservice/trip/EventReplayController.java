package cintie.railway.catalogservice.trip;

import java.util.Map;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/events/replay")
@RequiredArgsConstructor
public class EventReplayController {

    private final EventReplayService service;

    @PostMapping("/trip-scheduled")
    public Map<String, Integer> replayTripScheduled() {
        return Map.of("enqueued", service.replayScheduled());
    }
}
