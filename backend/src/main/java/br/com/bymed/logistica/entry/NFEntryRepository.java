package br.com.bymed.logistica.entry;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NFEntryRepository extends JpaRepository<NFEntry, Long> {
    List<NFEntry> findByItemIdOrderByCreatedAtDesc(Long itemId);
    List<NFEntry> findByEstornadaFalseOrderByCreatedAtDesc();
    List<NFEntry> findByNumeroNf(String numeroNf);
}
