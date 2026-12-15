package br.com.bymed.logistica.movement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

/**
 * Define as consultas de persistência do domínio de `Movement`.
 */
public interface MovementRepository extends JpaRepository<Movement, Long> {
    List<Movement> findByCreatedAtGreaterThanEqual(java.time.LocalDateTime data);
    List<Movement> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
        java.time.LocalDateTime inicio,
        java.time.LocalDateTime fim
    );

    List<Movement> findTop10ByEstornadaFalseOrderByCreatedAtDesc();
    List<Movement> findByEstornadaFalseOrderByCreatedAtDesc();
    List<Movement> findByTipoOrderByCreatedAtDesc(String tipo);
    List<Movement> findByPedidoNumeroOrderByCreatedAtDesc(String pedidoNumero);
    List<Movement> findByBarcode(String barcode);
    Optional<Movement> findFirstByTipoAndReferenciaIdAndEstornadaFalse(String tipo, Long referenciaId);

    Page<Movement> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Page<Movement> findByEstornadaFalseOrderByCreatedAtDesc(Pageable pageable);
    Page<Movement> findByTipoIgnoreCaseOrderByCreatedAtDesc(String tipo, Pageable pageable);
    Page<Movement> findByPedidoNumeroOrderByCreatedAtDesc(String pedidoNumero, Pageable pageable);
    Page<Movement> findByBarcodeOrderByCreatedAtDesc(String barcode, Pageable pageable);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM movimentacoes m, jsonb_array_elements(m.itens_json) AS elem WHERE (elem ->> 'item_id') = CAST(:itemId AS TEXT) OR (:codigo <> '' AND (elem ->> 'codigo') = :codigo))", nativeQuery = true)
    boolean existsByItemReference(@Param("itemId") Long itemId, @Param("codigo") String codigo);

    @Query(value = "SELECT DISTINCT m.* FROM movimentacoes m, jsonb_array_elements(m.itens_json) AS elem WHERE (elem ->> 'item_id') = CAST(:itemId AS TEXT) OR (:codigo <> '' AND (elem ->> 'codigo') = :codigo)", nativeQuery = true)
    List<Movement> findAllByItemReference(@Param("itemId") Long itemId, @Param("codigo") String codigo);
}
