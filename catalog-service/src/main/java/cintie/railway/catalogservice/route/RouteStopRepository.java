package cintie.railway.catalogservice.route;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RouteStopRepository extends JpaRepository<RouteStop, Long> {

    @EntityGraph(attributePaths = "station")
    List<RouteStop> findByRouteIdOrderByStopOrder(Long routeId);

    @EntityGraph(attributePaths = "station")
    List<RouteStop> findByRouteIdInOrderByRouteIdAscStopOrderAsc(Collection<Long> routeIds);

    int countByRouteId(Long routeId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM RouteStop s WHERE s.route.id = :routeId")
    void deleteByRouteId(@Param("routeId") Long routeId);
}
