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
 * Define as consultas de persistência do domínio de `ReshipmentLot`.
 */
public interface ReshipmentLotRepository extends JpaRepository<ReshipmentLot, Long> {
    List<ReshipmentLot> findByCreatedAtAfter(LocalDateTime createdAt);
    Optional<ReshipmentLot> findByBarcode(String barcode);
    List<ReshipmentLot> findByStatusOrderByCreatedAtDesc(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ReshipmentLot l WHERE l.barcode = :barcode")
    Optional<ReshipmentLot> findByBarcodeForUpdate(@Param("barcode") String barcode);
}
