package br.com.bymed.logistica.lot;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

/**
 * Define as consultas de persistência do domínio de `TransferLot`.
 */
public interface TransferLotRepository extends JpaRepository<TransferLot, Long> {
    List<TransferLot> findByCreatedAtAfter(LocalDateTime createdAt);
    Optional<TransferLot> findByBarcode(String barcode);
    List<TransferLot> findByStatusOrderByCreatedAtDesc(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM TransferLot l WHERE l.barcode = :barcode")
    Optional<TransferLot> findByBarcodeForUpdate(@Param("barcode") String barcode);
}
