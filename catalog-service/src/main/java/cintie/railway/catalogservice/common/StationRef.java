package cintie.railway.catalogservice.common;

import cintie.railway.catalogservice.station.Station;

/** Краткая ссылка на станцию в ответах API. */
public record StationRef(String code, String name) {
    public static StationRef of(Station s) {
        return new StationRef(s.getCode(), s.getName());
    }
}
