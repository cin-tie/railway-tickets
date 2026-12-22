package cintie.railway.orderservice.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "railway")
public record RailwayProperties(
        @DefaultValue("Europe/Minsk") String zone,
        @DefaultValue("10") int holdMinutes,
        @DefaultValue("2") int pendingTimeoutMinutes,
        @DefaultValue("4") int maxTicketsPerOrder) {

    public ZoneId zoneId() {
        return ZoneId.of(zone);
    }
}
