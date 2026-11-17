package br.com.bymed.logistica.occurrence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OccurrenceRepository extends JpaRepository<Occurrence, Long> {
    List<Occurrence> findByStatus(String status);
    List<Occurrence> findByPedidoNumero(String pedidoNumero);
    List<Occurrence> findByUserId(Long userId);
}
