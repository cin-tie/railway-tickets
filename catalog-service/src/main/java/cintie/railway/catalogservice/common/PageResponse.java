package cintie.railway.catalogservice.common;

import java.util.List;

/** Своя обёртка страницы: формат JSON стабилен и не зависит от внутренностей Spring Data. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}
