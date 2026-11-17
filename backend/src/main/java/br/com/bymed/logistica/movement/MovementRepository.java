package br.com.bymed.logistica.movement;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MovementRepository extends JpaRepository<Movement, Long> {
    List<Movement> findByEstornadaFalseOrderByCreatedAtDesc();
    List<Movement> findByTipoOrderByCreatedAtDesc(String tipo);
    List<Movement> findByPedidoNumeroOrderByCreatedAtDesc(String pedidoNumero);
    List<Movement> findByBarcode(String barcode);
}
