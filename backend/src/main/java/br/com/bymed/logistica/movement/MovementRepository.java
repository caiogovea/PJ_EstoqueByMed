package br.com.bymed.logistica.movement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MovementRepository extends JpaRepository<Movement, Long> {
    List<Movement> findByEstornadaFalseOrderByCreatedAtDesc();
    List<Movement> findByTipoOrderByCreatedAtDesc(String tipo);
    List<Movement> findByPedidoNumeroOrderByCreatedAtDesc(String pedidoNumero);
    List<Movement> findByBarcode(String barcode);

    @Query(value = """
        SELECT EXISTS (
            SELECT 1 FROM movimentacoes m,
            jsonb_array_elements(m.itens_json) AS elem
            WHERE (elem ->> 'item_id') = CAST(:itemId AS TEXT)
               OR (:codigo <> '' AND (elem ->> 'codigo') = :codigo)
        )
        """, nativeQuery = true)
    boolean existsByItemReference(@Param("itemId") Long itemId, @Param("codigo") String codigo);

    @Query(value = """
        SELECT DISTINCT m.* FROM movimentacoes m,
        jsonb_array_elements(m.itens_json) AS elem
        WHERE (elem ->> 'item_id') = CAST(:itemId AS TEXT)
           OR (:codigo <> '' AND (elem ->> 'codigo') = :codigo)
        """, nativeQuery = true)
    List<Movement> findAllByItemReference(@Param("itemId") Long itemId, @Param("codigo") String codigo);
}
