package br.com.bymed.logistica.lot;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ReshipmentLotRepository extends JpaRepository<ReshipmentLot, Long> {
    Optional<ReshipmentLot> findByBarcode(String barcode);
    List<ReshipmentLot> findByStatus(String status);
    List<ReshipmentLot> findByPedidoNumero(String pedidoNumero);
}
