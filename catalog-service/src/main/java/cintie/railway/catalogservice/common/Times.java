package cintie.railway.catalogservice.common;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import cintie.railway.catalogservice.station.Station;

/** Перевод момента времени в местное время станции. */
public final class Times {
    private Times() {}

    public static OffsetDateTime at(Instant instant, Station station) {
        return instant.atZone(ZoneId.of(station.getTimezone())).toOffsetDateTime();
    }

    /** Момент рейса + смещение остановки (в минутах); для отсутствующего смещения вернёт null. */
    public static OffsetDateTime at(Instant tripStart, Integer offsetMin, Station station) {
        return offsetMin == null ? null : at(tripStart.plus(Duration.ofMinutes(offsetMin)), station);
    }
}
