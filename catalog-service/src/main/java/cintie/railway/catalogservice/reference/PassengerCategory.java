package cintie.railway.catalogservice.reference;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class PassengerCategory {
    @Id
    private String code;
    private String name;
    private BigDecimal coefficient;
    private Integer maxAge;
}
