package cintie.railway.catalogservice.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "railway")
public record RailwayProperties(
        @DefaultValue("Europe/Minsk") String zone,
        @DefaultValue("BYN") String currency,
        @DefaultValue Sales sales) {

    public ZoneId zoneId() {
        return ZoneId.of(zone);
    }

    public record Sales(
            @DefaultValue("90") int openDaysAhead,
            @DefaultValue("10") int closeMinutesBeforeDeparture,
            @DefaultValue("4") int maxTicketsPerOrder) {}
}
