package br.com.bymed.logistica.lot;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.time.LocalDateTime;

/**
 * Define as consultas de persistência do domínio de `SaleLot`.
 */
public interface SaleLotRepository extends JpaRepository<SaleLot, Long> {
    List<SaleLot> findByCreatedAtAfter(LocalDateTime createdAt);
    Optional<SaleLot> findByBarcode(String barcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM SaleLot l WHERE l.barcode = :barcode")
    Optional<SaleLot> findByBarcodeForUpdate(@Param("barcode") String barcode);

    List<SaleLot> findByStatusOrderByCreatedAtDesc(String status);

    @Query(value = "SELECT DISTINCT jsonb_object_keys(l.pedidos_json) FROM lotes_venda l WHERE LOWER(l.status) <> 'cancelado' AND jsonb_typeof(l.pedidos_json) = 'object'", nativeQuery = true)
    Set<String> findAllImportedOrderNumbers();

    @Query(value = "SELECT * FROM lotes_venda l WHERE LOWER(l.status) <> 'cancelado' AND jsonb_exists(l.pedidos_json, :pedidoNumero) ORDER BY l.created_at DESC LIMIT 1", nativeQuery = true)
    List<SaleLot> findByPedidoNumero(@Param("pedidoNumero") String pedidoNumero);
}
