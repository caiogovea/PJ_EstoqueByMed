
package br.com.bymed.logistica.item;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findByAtivoTrue();

    List<Item> findByCategoriaIdAndAtivoTrue(Long categoriaId);

    Optional<Item> findByCodigoInterno(String codigoInterno);

    boolean existsByCodigoInterno(String codigoInterno);

    @Query("""
        SELECT i FROM Item i
        WHERE i.ativo = true
        AND (
            LOWER(i.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
            OR LOWER(i.codigoInterno) LIKE LOWER(CONCAT('%', :termo, '%'))
        )
        """)
    List<Item> pesquisar(@Param("termo") String termo);
}
