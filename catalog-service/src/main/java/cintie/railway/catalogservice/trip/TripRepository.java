package cintie.railway.catalogservice.trip;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripRepository extends JpaRepository<Trip, Long>, JpaSpecificationExecutor<Trip> {

    boolean existsByRouteIdAndDepartureAt(Long routeId, Instant departureAt);

    List<Trip> findByStatusAndDepartureAtAfterOrderByDepartureAt(TripStatus status, Instant after);

    /** Уже существующие отправления маршрута в диапазоне: нужны, чтобы генерация пропускала дубли. */
    @Query("""
            SELECT t.departureAt FROM Trip t
            WHERE t.route.id = :routeId AND t.departureAt >= :rangeFrom AND t.departureAt < :rangeTo
            """)
    List<Instant> findDepartures(@Param("routeId") Long routeId,
                                 @Param("rangeFrom") Instant rangeFrom,
                                 @Param("rangeTo") Instant rangeTo);
}
