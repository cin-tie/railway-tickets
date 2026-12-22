package cintie.railway.inventoryservice.events;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Планировщики: публикатор outbox и освобождение просроченных броней. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
