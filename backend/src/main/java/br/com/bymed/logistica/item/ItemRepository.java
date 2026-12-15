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

    @EntityGraph(attributePaths = "categoria")
    List<Item> findByAtivoTrue();

    @EntityGraph(attributePaths = "categoria")
    List<Item> findByCategoriaIdAndAtivoTrue(Long categoriaId);

    Optional<Item> findByCodigoInterno(String codigoInterno);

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
