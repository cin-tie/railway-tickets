package cintie.railway.passengerservice.account;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByKeycloakId(UUID keycloakId);

    Optional<Account> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /**
     * Вставка без ошибки при конфликте (одновременные первые запросы одного пользователя).
     * Выигрывает один, остальные молча ничего не делают и затем читают готовую запись.
     */
    @Modifying
    @Query(value = """
            INSERT INTO account (id, keycloak_id, email) VALUES (:id, :keycloakId, :email)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("keycloakId") UUID keycloakId, @Param("email") String email);

    /** Поиск по email, ФИО, номеру документа и телефону любого пассажира учётной записи. */
    @Query("""
            SELECT a FROM Account a
            WHERE lower(a.email) LIKE :like
               OR EXISTS (SELECT 1 FROM Traveler t WHERE t.accountId = a.id AND (
                      lower(t.lastName) LIKE :like OR lower(t.firstName) LIKE :like
                   OR lower(t.documentNumber) LIKE :like OR t.phone LIKE :phoneLike))
            """)
    Page<Account> search(@Param("like") String like, @Param("phoneLike") String phoneLike, Pageable pageable);
}
