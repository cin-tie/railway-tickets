package cintie.railway.catalogservice.route;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RouteRepository extends JpaRepository<Route, Long> {

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    @Override
    @EntityGraph(attributePaths = "train")
    List<Route> findAll(Sort sort);

    /** По маршруту уже созданы рейсы (таблица trip из миграции V5). */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM trip WHERE route_id = :id)", nativeQuery = true)
    boolean hasTrips(@Param("id") Long id);
}
