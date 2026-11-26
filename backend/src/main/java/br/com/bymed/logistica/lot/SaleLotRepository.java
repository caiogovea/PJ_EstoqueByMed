package br.com.bymed.logistica.lot;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SaleLotRepository extends JpaRepository<SaleLot, Long> {

    Optional<SaleLot> findByBarcode(String barcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT l FROM SaleLot l
        WHERE l.barcode = :barcode
        """)
    Optional<SaleLot> findByBarcodeForUpdate(
        @Param("barcode") String barcode
    );

    List<SaleLot> findByStatusOrderByCreatedAtDesc(String status);
}
