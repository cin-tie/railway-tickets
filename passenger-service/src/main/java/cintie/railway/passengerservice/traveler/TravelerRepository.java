package cintie.railway.passengerservice.traveler;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TravelerRepository extends JpaRepository<Traveler, UUID> {

    /** Сначала «Я», потом по алфавиту. */
    List<Traveler> findByAccountIdOrderBySelfDescLastNameAscFirstNameAsc(UUID accountId);

    List<Traveler> findByAccountIdInOrderBySelfDescLastNameAscFirstNameAsc(Collection<UUID> accountIds);

    List<Traveler> findByAccountIdAndIdIn(UUID accountId, Collection<UUID> ids);

    Optional<Traveler> findByIdAndAccountId(UUID id, UUID accountId);

    Optional<Traveler> findByAccountIdAndSelfTrue(UUID accountId);

    long countByAccountId(UUID accountId);

    boolean existsByAccountIdAndDocumentNumber(UUID accountId, String documentNumber);

    boolean existsByAccountIdAndDocumentNumberAndIdNot(UUID accountId, String documentNumber, UUID id);
}
