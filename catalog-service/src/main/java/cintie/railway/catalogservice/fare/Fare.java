package cintie.railway.catalogservice.fare;

import java.math.BigDecimal;
import java.time.LocalDate;

import cintie.railway.catalogservice.reference.CarriageType;
import cintie.railway.catalogservice.route.Route;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Fare {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id")
    private Route route;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "carriage_type_id")
    private CarriageType carriageType;

    private BigDecimal pricePerKm;
    private LocalDate validFrom;
    private LocalDate validTo;   // null = действует бессрочно
}
