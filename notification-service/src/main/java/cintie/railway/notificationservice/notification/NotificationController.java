package cintie.railway.notificationservice.notification;

import java.util.UUID;

import cintie.railway.notificationservice.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @GetMapping
    public PageResponse<NotificationDto.Response> list(@RequestParam(required = false) UUID orderId,
                                                       @RequestParam(required = false) NotificationStatus status,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return service.list(orderId, status, page, size);
    }

    @GetMapping("/{id}")
    public NotificationDto.Response get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/{id}/retry")
    public NotificationDto.Response retry(@PathVariable UUID id) {
        return service.retry(id);
    }
}
