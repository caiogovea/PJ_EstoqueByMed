package br.com.bymed.logistica.movement;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MovementRepository extends JpaRepository<Movement, Long> {
    List<Movement> findByTipo(String tipo);
    List<Movement> findByEstornadaFalse();
    List<Movement> findByPedidoNumero(String pedidoNumero);
    List<Movement> findByBarcode(String barcode);
    List<Movement> findByReferenciaId(Long referenciaId);
}
