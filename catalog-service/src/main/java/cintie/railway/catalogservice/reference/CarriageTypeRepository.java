package cintie.railway.catalogservice.reference;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CarriageTypeRepository extends JpaRepository<CarriageType, Long> {

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    Optional<CarriageType> findByCode(String code);

    List<CarriageType> findByCodeIn(Collection<String> codes);

    /** Тип вагона уже вошёл в состав какого-нибудь поезда или рейса. */
    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM train_carriage WHERE carriage_type_id = :id)
                OR EXISTS (SELECT 1 FROM trip_carriage  WHERE carriage_type_id = :id)
            """, nativeQuery = true)
    boolean isInUse(@Param("id") Long id);
}
