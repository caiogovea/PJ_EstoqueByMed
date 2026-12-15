package br.com.bymed.logistica.occurrence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.time.LocalDateTime;

/**
 * Define as consultas de persistência do domínio de `Occurrence`.
 */
public interface OccurrenceRepository extends JpaRepository<Occurrence, Long> {
    List<Occurrence> findByCreatedAtAfter(LocalDateTime createdAt);
    List<Occurrence> findAllByOrderByCreatedAtDesc();
    List<Occurrence> findByStatusIgnoreCaseOrderByCreatedAtDesc(String status);
    List<Occurrence> findByPedidoNumeroOrderByCreatedAtDesc(String pedidoNumero);
}
