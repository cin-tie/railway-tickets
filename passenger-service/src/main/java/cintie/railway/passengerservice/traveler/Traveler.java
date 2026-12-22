package cintie.railway.passengerservice.traveler;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "traveler")
@Getter
@Setter
public class Traveler {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Простая ссылка на учётную запись (внешний ключ есть в БД), без лишней ленивой загрузки. */
    private UUID accountId;

    @Column(name = "is_self")
    private boolean self;

    private String lastName;
    private String firstName;
    private String middleName;
    private LocalDate birthDate;
    private String phone;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private DocumentType documentType;

    private String documentNumber;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    @PreUpdate
    protected void touch() {
        updatedAt = Instant.now();
    }
}
