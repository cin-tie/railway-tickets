package cintie.railway.catalogservice.train;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainCarriageRepository extends JpaRepository<TrainCarriage, Long> {

    @EntityGraph(attributePaths = "carriageType")
    List<TrainCarriage> findByTrainIdOrderByCarriageNumber(Long trainId);

    /** Состав сразу для нескольких поездов одним запросом (чтобы не делать запрос на каждый поезд). */
    @EntityGraph(attributePaths = "carriageType")
    List<TrainCarriage> findByTrainIdInOrderByTrainIdAscCarriageNumberAsc(Collection<Long> trainIds);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM TrainCarriage c WHERE c.train.id = :trainId")
    void deleteByTrainId(@Param("trainId") Long trainId);
}
