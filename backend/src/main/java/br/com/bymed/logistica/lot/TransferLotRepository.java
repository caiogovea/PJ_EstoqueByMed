package br.com.bymed.logistica.lot;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TransferLotRepository extends JpaRepository<TransferLot, Long> {
    Optional<TransferLot> findByBarcode(String barcode);
    List<TransferLot> findByStatusOrderByCreatedAtDesc(String status);
}
