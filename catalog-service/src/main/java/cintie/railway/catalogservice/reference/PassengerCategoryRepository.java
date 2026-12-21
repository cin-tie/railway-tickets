package cintie.railway.catalogservice.reference;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PassengerCategoryRepository extends JpaRepository<PassengerCategory, String> {
    /** Есть ли другая категория без ограничения возраста («взрослая»). */
    boolean existsByMaxAgeIsNullAndCodeNot(String code);
}
