package br.com.bymed.logistica.lot;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SaleLotRepository extends JpaRepository<SaleLot, Long> {
    Optional<SaleLot> findByBarcode(String barcode);
    List<SaleLot> findByStatusOrderByCreatedAtDesc(String status);
}
