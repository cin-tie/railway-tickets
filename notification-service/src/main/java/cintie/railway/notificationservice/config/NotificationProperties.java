package cintie.railway.notificationservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Configuration;

@ConfigurationProperties(prefix = "railway.notification")
public record NotificationProperties(
        @DefaultValue("no-reply@railway.local") String from,
        @DefaultValue("5") int maxAttempts,
        @DefaultValue("10") int retryBaseSeconds,
        @DefaultValue("120") int leaseSeconds,
        @DefaultValue("20") int batchSize) {

    @Configuration
    @EnableConfigurationProperties(NotificationProperties.class)
    static class Registration {
    }
}
