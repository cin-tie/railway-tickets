package cintie.railway.paymentservice.payment;

import java.util.UUID;

import cintie.railway.paymentservice.common.PageResponse;
import cintie.railway.paymentservice.gateway.EmulatorSettings;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentQueryService query;
    private final EmulatorSettings emulator;

    @GetMapping
    public PageResponse<PaymentDto.Response> list(@RequestParam(required = false) UUID orderId,
                                                  @RequestParam(required = false) PaymentStatus status,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return query.list(orderId, status, page, size);
    }

    @GetMapping("/emulator")
    public PaymentDto.EmulatorView emulator() {
        return emulator.view();
    }

    /** Изменение поведения эмулятора на лету (доля отказов, задержка). Действует на один экземпляр сервиса. */
    @PutMapping("/emulator")
    public PaymentDto.EmulatorView updateEmulator(@Valid @RequestBody PaymentDto.EmulatorRequest req) {
        return emulator.update(req.failureRate(), req.delayMinMs(), req.delayMaxMs());
    }
}
