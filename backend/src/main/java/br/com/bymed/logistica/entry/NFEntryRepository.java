package br.com.bymed.logistica.entry;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NFEntryRepository extends JpaRepository<NFEntry, Long> {
    List<NFEntry> findByItemId(Long itemId);
    List<NFEntry> findByEstornadaFalse();
    List<NFEntry> findByNumeroNF(String numeroNF);
}
