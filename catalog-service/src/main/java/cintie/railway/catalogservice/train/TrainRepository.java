package cintie.railway.catalogservice.train;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainRepository extends JpaRepository<Train, Long> {
    boolean existsByNumber(String number);

    boolean existsByNumberAndIdNot(String number, Long id);
}
