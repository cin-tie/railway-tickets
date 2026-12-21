package cintie.railway.catalogservice.trip;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Составной ключ таблицы trip_carriage: (trip_id, carriage_number). */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class TripCarriageId implements Serializable {
    @Column(name = "trip_id")
    private Long tripId;

    @Column(name = "carriage_number")
    private Integer carriageNumber;
}
