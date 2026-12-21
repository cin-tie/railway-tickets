package cintie.railway.catalogservice.trip;

import cintie.railway.catalogservice.reference.CarriageType;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import lombok.Getter;
import lombok.Setter;

/** Снимок вагона в составе рейса. */
@Entity
@Getter
@Setter
public class TripCarriage {
    @EmbeddedId
    private TripCarriageId id;

    @MapsId("tripId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id")
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "carriage_type_id")
    private CarriageType carriageType;
}
