package br.com.bymed.logistica.occurrence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OccurrenceRepository extends JpaRepository<Occurrence, Long> {
    List<Occurrence> findAllByOrderByCreatedAtDesc();
    List<Occurrence> findByStatusIgnoreCaseOrderByCreatedAtDesc(String status);
    List<Occurrence> findByPedidoNumeroOrderByCreatedAtDesc(String pedidoNumero);
}
