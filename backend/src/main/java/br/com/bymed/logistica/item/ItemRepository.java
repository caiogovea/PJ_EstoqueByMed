package br.com.bymed.logistica.item;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Define as consultas de persistência do domínio de `Item`.
 */
public interface ItemRepository extends JpaRepository<Item, Long> {

    interface DashboardRow {
        Long getId();
        String getNome();
        String getCodigoInterno();
        java.math.BigDecimal getEstoqueMinimo();
        java.math.BigDecimal getQuantidadeEstoque();
        java.math.BigDecimal getQuantidadeReservada();
        java.math.BigDecimal getLimiteCriticoPct();
        java.math.BigDecimal getLimiteBomPct();
        Boolean getAtivo();
    }

    @EntityGraph(attributePaths = "categoria")
    List<Item> findByAtivoTrue();

    @Query("""
        SELECT i.id AS id, i.nome AS nome, i.codigoInterno AS codigoInterno,
               i.estoqueMinimo AS estoqueMinimo, i.quantidadeEstoque AS quantidadeEstoque,
               i.quantidadeReservada AS quantidadeReservada,
               i.limiteCriticoPct AS limiteCriticoPct, i.limiteBomPct AS limiteBomPct,
               i.ativo AS ativo
        FROM Item i WHERE i.ativo = true
        """)
    List<DashboardRow> findDashboardRowsByAtivoTrue();

    @EntityGraph(attributePaths = "categoria")
    List<Item> findByCategoriaIdAndAtivoTrue(Long categoriaId);

    Optional<Item> findByCodigoInterno(String codigoInterno);

    List<Item> findByCodigoInternoIn(Collection<String> codigosInternos);

    boolean existsByCodigoInterno(String codigoInterno);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i FROM Item i
        WHERE i.id IN :ids
        ORDER BY i.id
        """)
    List<Item> findAllByIdForUpdate(@Param("ids") Collection<Long> ids);

    @EntityGraph(attributePaths = "categoria")
    @Query("""
        SELECT i FROM Item i
        WHERE i.ativo = true
        AND (
            LOWER(i.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
            OR LOWER(i.codigoInterno) LIKE LOWER(CONCAT('%', :termo, '%'))
        )
        """)
    List<Item> pesquisar(@Param("termo") String termo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Item i WHERE i.id = :id")
    Optional<Item> findByIdForUpdate(@Param("id") Long id);
}
