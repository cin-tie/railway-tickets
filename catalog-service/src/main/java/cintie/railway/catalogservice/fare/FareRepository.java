package cintie.railway.catalogservice.fare;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FareRepository extends JpaRepository<Fare, Long> {

    @EntityGraph(attributePaths = {"route", "carriageType"})
    List<Fare> findAllByOrderByRouteIdAscCarriageTypeIdAscValidFromAsc();

    @EntityGraph(attributePaths = {"route", "carriageType"})
    List<Fare> findByRouteIdOrderByCarriageTypeIdAscValidFromAsc(Long routeId);

    @Override
    @EntityGraph(attributePaths = {"route", "carriageType"})
    Optional<Fare> findById(Long id);

    /** Сколько других тарифов этого маршрута и типа вагона пересекаются с периодом [periodFrom; periodTo]. */
    @Query("""
            SELECT COUNT(f) FROM Fare f
            WHERE f.route.id = :routeId AND f.carriageType.id = :typeId AND f.id <> :excludeId
              AND f.validFrom <= :periodTo
              AND (f.validTo IS NULL OR f.validTo >= :periodFrom)
            """)
    long countOverlapping(@Param("routeId") Long routeId, @Param("typeId") Long typeId,
                          @Param("excludeId") Long excludeId,
                          @Param("periodFrom") LocalDate periodFrom, @Param("periodTo") LocalDate periodTo);

    /** Тарифы маршрута, действующие на указанную дату (по одному на тип вагона, это гарантирует БД). */
    @Query("""
            SELECT f FROM Fare f JOIN FETCH f.carriageType
            WHERE f.route.id = :routeId AND f.validFrom <= :date
              AND (f.validTo IS NULL OR f.validTo >= :date)
            """)
    List<Fare> findActive(@Param("routeId") Long routeId, @Param("date") LocalDate date);
}
