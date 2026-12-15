package br.com.bymed.logistica.entry;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Define as consultas de persistência do domínio de `NFEntry`.
 */
public interface NFEntryRepository extends JpaRepository<NFEntry, Long> {
    @Override
    @EntityGraph(attributePaths = "item")
    List<NFEntry> findAll();

    @Override
    @EntityGraph(attributePaths = "item")
    Optional<NFEntry> findById(Long id);

    @EntityGraph(attributePaths = "item")
    List<NFEntry> findByItemIdOrderByCreatedAtDesc(Long itemId);

    @EntityGraph(attributePaths = "item")
    List<NFEntry> findByEstornadaFalseOrderByCreatedAtDesc();

    List<NFEntry> findByNumeroNf(String numeroNf);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM NFEntry e JOIN FETCH e.item WHERE e.id = :id")
    Optional<NFEntry> findByIdForUpdate(@Param("id") Long id);
}
