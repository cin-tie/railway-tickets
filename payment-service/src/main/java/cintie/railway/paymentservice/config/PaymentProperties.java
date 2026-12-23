package cintie.railway.paymentservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Configuration;

@ConfigurationProperties(prefix = "railway.payment")
public record PaymentProperties(
        @DefaultValue("0.1") double failureRate,
        @DefaultValue("100") int delayMinMs,
        @DefaultValue("300") int delayMaxMs) {

    @Configuration
    @EnableConfigurationProperties(PaymentProperties.class)
    static class Registration {
    }
}
