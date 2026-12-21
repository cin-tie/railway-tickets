package cintie.railway.catalogservice.trip;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripCarriageRepository extends JpaRepository<TripCarriage, TripCarriageId> {

    @Query("""
            SELECT c FROM TripCarriage c JOIN FETCH c.carriageType
            WHERE c.trip.id = :tripId ORDER BY c.id.carriageNumber
            """)
    List<TripCarriage> findByTrip(@Param("tripId") Long tripId);
}
