package cintie.railway.orderservice.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "railway")
public record RailwayProperties(
        @DefaultValue("Europe/Minsk") String zone,
        @DefaultValue("10") int holdMinutes,
        @DefaultValue("2") int pendingTimeoutMinutes,
        @DefaultValue("4") int maxTicketsPerOrder,
        @DefaultValue Refund refund) {

    public ZoneId zoneId() {
        return ZoneId.of(zone);
    }

    public record Refund(
            @DefaultValue("24") int fullHours,
            @DefaultValue("3") int minHours,
            @DefaultValue("70") int partialPercent) {}
}
